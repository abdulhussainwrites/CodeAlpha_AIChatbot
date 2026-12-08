import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/**
 * The "machine learning" part of the bot: TF-IDF + cosine similarity.
 *
 * TF-IDF gives every keyword a weight: rare, meaningful words (like "polymorphism")
 * count more than words that appear in almost every question.
 * Each known phrasing of a question becomes a vector of weights. The user's question
 * is turned into a vector too, and the phrasing pointing in the most similar direction
 * (highest cosine similarity, 0 to 1) wins - and its entry gives the answer.
 *
 * It also finds "related" entries by comparing whole entries (questions + answers).
 */
public class FaqMatcher {

    /** The best entry found, and how sure we are (score between 0 and 1). */
    public static class Match {
        public final FaqEntry entry;
        public final double score;

        Match(FaqEntry entry, double score) {
            this.entry = entry;
            this.score = score;
        }
    }

    /** One way of asking a question, linked to the entry it belongs to. */
    private static class Phrase {
        final FaqEntry entry;
        final List<String> tokens;

        Phrase(FaqEntry entry, List<String> tokens) {
            this.entry = entry;
            this.tokens = tokens;
        }
    }

    private static final int MAX_RELATED = 2;
    private static final double MIN_RELATED_SCORE = 0.12;

    private final List<FaqEntry> entries;
    private final List<Phrase> phrases = new ArrayList<>();
    private final Map<String, Double> idf = new HashMap<>();
    private final List<Map<String, Double>> vectors = new ArrayList<>();
    private final List<Double> norms = new ArrayList<>();
    private final double unknownIdf;
    private final Map<FaqEntry, List<FaqEntry>> related = new IdentityHashMap<>();

    public FaqMatcher(List<FaqEntry> entries) {
        this.entries = entries;

        for (FaqEntry entry : entries) {
            for (String question : entry.getAllQuestions()) {
                List<String> tokens = TextProcessor.tokens(question);
                if (!tokens.isEmpty()) {
                    phrases.add(new Phrase(entry, tokens));
                }
            }
        }

        // Step 1: count in how many phrasings each word appears
        Map<String, Integer> documentFrequency = new HashMap<>();
        for (Phrase phrase : phrases) {
            for (String word : new HashSet<>(phrase.tokens)) {
                documentFrequency.merge(word, 1, Integer::sum);
            }
        }

        // Step 2: rare words get a bigger weight (IDF)
        int n = phrases.size();
        for (Map.Entry<String, Integer> e : documentFrequency.entrySet()) {
            idf.put(e.getKey(), Math.log((n + 1.0) / (e.getValue() + 1.0)) + 1.0);
        }
        unknownIdf = Math.log(n + 1.0) + 1.0; // words we have never seen count as very "rare"

        // Step 3: build a weighted vector for every phrasing
        for (Phrase phrase : phrases) {
            Map<String, Double> vector = vectorize(phrase.tokens);
            vectors.add(vector);
            norms.add(norm(vector));
        }

        buildRelated();
    }

    /** Finds the entry whose question is most similar to the user's text. Returns null if nothing matches. */
    public Match findBest(String userText) {
        List<String> tokens = fixTypos(TextProcessor.tokens(userText));
        if (tokens.isEmpty()) {
            return null;
        }

        Map<String, Double> queryVector = vectorize(tokens);
        double queryNorm = norm(queryVector);
        if (queryNorm == 0) {
            return null;
        }

        FaqEntry bestEntry = null;
        double bestScore = 0;
        for (int i = 0; i < phrases.size(); i++) {
            double phraseNorm = norms.get(i);
            if (phraseNorm == 0) {
                continue;
            }
            double dot = 0;
            Map<String, Double> phraseVector = vectors.get(i);
            for (Map.Entry<String, Double> e : queryVector.entrySet()) {
                Double weight = phraseVector.get(e.getKey());
                if (weight != null) {
                    dot += e.getValue() * weight;
                }
            }
            double score = dot / (queryNorm * phraseNorm);
            if (score > bestScore) {
                bestScore = score;
                bestEntry = phrases.get(i).entry;
            }
        }
        return bestEntry == null ? null : new Match(bestEntry, bestScore);
    }

    /** The main questions of up to two entries that are closest in topic to the given entry. */
    public List<String> getRelatedQuestions(FaqEntry entry) {
        List<String> questions = new ArrayList<>();
        List<FaqEntry> list = related.get(entry);
        if (list != null) {
            for (FaqEntry other : list) {
                questions.add(other.getQuestion());
            }
        }
        return questions;
    }

    // ---------- Typo correction ----------

    /** Replaces unknown words with the closest known word (e.g. "polymorphsim" -> "polymorphism"). */
    private List<String> fixTypos(List<String> tokens) {
        List<String> fixed = new ArrayList<>();
        for (String token : tokens) {
            if (idf.containsKey(token) || token.length() < 4) {
                fixed.add(token);
                continue;
            }
            int allowed = token.length() <= 6 ? 1 : 2;
            String closest = null;
            int closestDistance = allowed + 1;
            for (String known : idf.keySet()) {
                if (Math.abs(known.length() - token.length()) > allowed) {
                    continue;
                }
                int distance = TextProcessor.editDistance(token, known);
                if (distance < closestDistance) {
                    closestDistance = distance;
                    closest = known;
                }
            }
            fixed.add(closest != null ? closest : token);
        }
        return fixed;
    }

    // ---------- Vector maths ----------

    private Map<String, Double> vectorize(List<String> tokens) {
        Map<String, Integer> counts = new HashMap<>();
        for (String token : tokens) {
            counts.merge(token, 1, Integer::sum);
        }
        Map<String, Double> vector = new HashMap<>();
        for (Map.Entry<String, Integer> e : counts.entrySet()) {
            double weight = e.getValue() * (idf.containsKey(e.getKey()) ? idf.get(e.getKey()) : unknownIdf);
            vector.put(e.getKey(), weight);
        }
        return vector;
    }

    private double norm(Map<String, Double> vector) {
        double sum = 0;
        for (double value : vector.values()) {
            sum += value * value;
        }
        return Math.sqrt(sum);
    }

    // ---------- Related topics ----------

    /** Compares whole entries (questions + answer text) to suggest "you may also ask" questions. */
    private void buildRelated() {
        int n = entries.size();
        if (n < 3) {
            return;
        }

        List<Map<String, Integer>> counts = new ArrayList<>();
        Map<String, Integer> documentFrequency = new HashMap<>();
        for (FaqEntry entry : entries) {
            StringBuilder text = new StringBuilder();
            for (String question : entry.getAllQuestions()) {
                text.append(question).append(' ');
            }
            text.append(entry.getAnswer());

            Map<String, Integer> wordCounts = new HashMap<>();
            for (String token : TextProcessor.tokens(text.toString())) {
                wordCounts.merge(token, 1, Integer::sum);
            }
            counts.add(wordCounts);
            for (String word : wordCounts.keySet()) {
                documentFrequency.merge(word, 1, Integer::sum);
            }
        }

        List<Map<String, Double>> docs = new ArrayList<>();
        for (Map<String, Integer> wordCounts : counts) {
            Map<String, Double> vector = new HashMap<>();
            double sum = 0;
            for (Map.Entry<String, Integer> e : wordCounts.entrySet()) {
                double weight = (1 + Math.log(e.getValue()))
                        * (Math.log((n + 1.0) / (documentFrequency.get(e.getKey()) + 1.0)) + 1.0);
                vector.put(e.getKey(), weight);
                sum += weight * weight;
            }
            double length = Math.sqrt(sum);
            for (Map.Entry<String, Double> e : vector.entrySet()) {
                e.setValue(e.getValue() / length);
            }
            docs.add(vector);
        }

        for (int i = 0; i < n; i++) {
            int[] best = new int[MAX_RELATED];
            double[] bestScore = new double[MAX_RELATED];
            for (int k = 0; k < MAX_RELATED; k++) {
                best[k] = -1;
                bestScore[k] = MIN_RELATED_SCORE;
            }
            for (int j = 0; j < n; j++) {
                if (i == j) {
                    continue;
                }
                double dot = 0;
                Map<String, Double> a = docs.get(i);
                Map<String, Double> b = docs.get(j);
                for (Map.Entry<String, Double> e : a.entrySet()) {
                    Double other = b.get(e.getKey());
                    if (other != null) {
                        dot += e.getValue() * other;
                    }
                }
                // insert into the top-N list if it beats the weakest current entry
                for (int k = 0; k < MAX_RELATED; k++) {
                    if (dot > bestScore[k]) {
                        for (int m = MAX_RELATED - 1; m > k; m--) {
                            best[m] = best[m - 1];
                            bestScore[m] = bestScore[m - 1];
                        }
                        best[k] = j;
                        bestScore[k] = dot;
                        break;
                    }
                }
            }
            List<FaqEntry> list = new ArrayList<>();
            for (int k = 0; k < MAX_RELATED; k++) {
                if (best[k] >= 0) {
                    list.add(entries.get(best[k]));
                }
            }
            related.put(entries.get(i), list);
        }
    }
}