import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

/**
 * NLP toolbox: turns a sentence into a clean list of "keywords" the bot can compare.
 *
 * Steps: lowercase -> remove punctuation -> split into words (tokenization)
 *        -> drop filler words (stop words) -> map similar words to one word (synonyms)
 *        -> cut words down to their root (stemming).
 *
 * Example: "How do I submit my tasks?"  ->  [submit, task]
 */
public final class TextProcessor {

    private TextProcessor() {
    }

    /** Very common words that carry no real meaning for matching. */
    private static final Set<String> STOP_WORDS = new HashSet<>(Arrays.asList(
            "a", "an", "the", "is", "are", "was", "were", "be", "been", "am", "do", "does", "did", "done",
            "i", "me", "my", "mine", "you", "your", "yours", "we", "us", "our", "he", "she", "it", "its",
            "they", "them", "their", "this", "that", "these", "those", "to", "of", "in", "on", "at", "for",
            "from", "with", "by", "as", "into", "than", "and", "or", "but", "so", "if", "then", "can",
            "could", "will", "would", "should", "shall", "may", "might", "must", "please", "tell",
            "explain", "what", "whats", "how", "when", "where", "who", "whom", "which", "why", "about",
            "there", "here", "any", "some", "get", "give", "know", "want", "need", "let", "just", "also",
            "very", "really", "u", "ur", "r", "after", "only", "between", "detail", "detailed", "elaborate",
            "thoroughly", "depth", "indepth", "example", "examples", "briefly", "simple", "simply",
            "meaning", "define", "definition", "describe", "concept", "concepts", "topic", "usage", "used",
            "use", "uses", "working", "tutorial", "guide", "learn", "understand", "teach", "show",
            "explanation", "overview", "introduction", "intro", "basic", "basics",
            "everything", "more", "mean", "means"));

    /** Different words that mean the same thing for our topic. */
    private static final Map<String, String> SYNONYMS = new HashMap<>();

    static {
        String[][] pairs = {
                {"cert", "certificate"}, {"certification", "certificate"}, {"certificates", "certificate"},
                {"repo", "repository"}, {"repos", "repository"}, {"repositories", "repository"},
                {"submission", "submit"}, {"submissions", "submit"}, {"submitted", "submit"},
                {"submitting", "submit"}, {"upload", "submit"}, {"uploading", "submit"},
                {"mail", "email"}, {"phone", "contact"}, {"call", "contact"}, {"reach", "contact"},
                {"jobs", "job"}, {"placement", "job"}, {"placements", "job"}, {"hiring", "job"},
                {"employment", "job"}, {"cv", "resume"},
                {"lor", "recommendation"}, {"deadline", "deadline"}, {"timeline", "deadline"},
                {"timeframe", "deadline"}, {"duration", "deadline"}, {"due", "deadline"},
                {"assignment", "task"}, {"assignments", "task"},
                {"oops", "oop"}, {"coding", "code"}, {"programming", "program"},
                {"benefit", "perk"}, {"benefits", "perk"}, {"perks", "perk"},
                {"vs", "difference"}, {"versus", "difference"}, {"differ", "difference"},
                {"differences", "difference"}, {"difference", "difference"},
                {"bot", "chatbot"},
                {"one", "1"}, {"two", "2"}, {"three", "3"}, {"four", "4"}, {"send", "submit"},
                {"inherit", "inheritance"}, {"inherits", "inheritance"}, {"inherited", "inheritance"},
                {"inheriting", "inheritance"}, {"polymorphic", "polymorphism"},
                {"overriding", "override"}, {"overrides", "override"}, {"overridden", "override"},
                {"overloading", "overload"}, {"overloaded", "overload"}, {"overloads", "overload"},
                {"synchronized", "synchronization"}, {"synchronize", "synchronization"},
                {"synchronise", "synchronization"}, {"synchronisation", "synchronization"},
                {"concurrency", "multithread"}, {"concurrent", "multithread"}, {"multithreading", "multithread"},
                {"threading", "thread"}, {"threads", "thread"}, {"gc", "garbage"},
                {"exceptions", "exception"}, {"abstraction", "abstract"}, {"abstracts", "abstract"},
                {"encapsulate", "encapsulation"}, {"constructors", "constructor"},
                {"latest", "latest"}, {"newest", "latest"}, {"recent", "latest"}, {"recently", "latest"},
                {"current", "latest"}, {"upcoming", "latest"}, {"newly", "latest"},
                {"llms", "llm"}, {"chatgpt", "gpt"}, {"openai", "gpt"}, {"google", "gemini"},
                {"anthropic", "claude"}, {"opensource", "openweight"}, {"opensourced", "openweight"},
                {"programmer", "developer"}, {"programmers", "developer"}, {"coder", "developer"},
                {"jdbc", "jdbc"}, {"oop", "oop"}
        };
        for (String[] pair : pairs) {
            SYNONYMS.put(pair[0], pair[1]);
        }
    }

    /** Two-word phrases that should be treated as one word. */
    private static final String[][] COMPOUNDS = {
            {"array list", "arraylist"}, {"hash map", "hashmap"}, {"hash set", "hashset"},
            {"linked list", "linkedlist"}, {"tree map", "treemap"}, {"tree set", "treeset"},
            {"linked hash map", "linkedhashmap"}, {"string builder", "stringbuilder"},
            {"string buffer", "stringbuffer"}, {"multi threading", "multithread"}, {"multi thread", "multithread"},
            {"multi threaded", "multithread"}, {"garbage collector", "garbage collection"},
            {"spring boot", "springboot"}, {"hash code", "hashcode"}, {"to string", "tostring"},
            {"open source", "openweight"}, {"open weight", "openweight"}, {"open weights", "openweight"},
            {"chat gpt", "gpt"}, {"git hub", "github"}, {"priority queue", "priorityqueue"},
            {"try with resources", "trywithresources"}, {"design patterns", "design pattern"},
            {"functional interface", "functionalinterface"}, {"access modifier", "accessmodifier"},
            {"access modifiers", "accessmodifier"}, {"super class", "superclass"}, {"sub class", "subclass"},
            {"call by value", "passbyvalue"}, {"pass by value", "passbyvalue"},
            {"pass by reference", "passbyvalue"}, {"call by reference", "passbyvalue"}
    };

    /** Converts a sentence into a list of clean keywords (stems). */
    public static List<String> tokens(String text) {
        List<String> result = new ArrayList<>();
        if (text == null) {
            return result;
        }
        String clean = text.toLowerCase(Locale.ROOT)
                .replace("'", "")
                .replace("\u2019", "")
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
        if (clean.isEmpty()) {
            return result;
        }
        clean = joinCompounds(clean);
        for (String word : clean.split(" ")) {
            if (STOP_WORDS.contains(word) || isFillerTypo(word)) {
                continue;
            }
            String base = SYNONYMS.containsKey(word) ? SYNONYMS.get(word) : word;
            result.add(stem(base));
        }
        return result;
    }

    /** Long filler words that people often misspell: "explian" is treated like "explain". */
    private static final String[] FILLER_WORDS = {"explain", "describe", "between", "detail", "example", "elaborate"};

    private static boolean isFillerTypo(String word) {
        if (word.length() < 6) {
            return false;
        }
        for (String filler : FILLER_WORDS) {
            if (editDistance(word, filler) == 1) {
                return true;
            }
        }
        return false;
    }

    private static String joinCompounds(String clean) {
        String padded = " " + clean + " ";
        for (String[] pair : COMPOUNDS) {
            padded = padded.replace(" " + pair[0] + " ", " " + pair[1] + " ");
        }
        return padded.trim();
    }

    /** Lowercase text with only letters, digits and single spaces (used for pattern matching). */
    public static String normalize(String text) {
        return text.toLowerCase(Locale.ROOT)
                .replace("'", "")
                .replace("\u2019", "")
                .replaceAll("[^a-z0-9]+", " ")
                .trim();
    }

    /**
     * A tiny stemmer: chops common endings so "tasks", "tasking" and "tasked" look alike.
     * It does not need to be perfect - it only has to treat the question and the
     * stored FAQ in the same way.
     */
    public static String stem(String word) {
        int len = word.length();
        if (len <= 3) {
            return word;
        }
        if (word.endsWith("ies") && len > 4) {
            return word.substring(0, len - 3) + "y";
        }
        if (word.endsWith("sses")) {
            return word.substring(0, len - 2);
        }
        if (word.endsWith("ing") && len > 5 && hasVowel(word.substring(0, len - 3))) {
            return undouble(word.substring(0, len - 3));
        }
        if (word.endsWith("ed") && len > 4 && hasVowel(word.substring(0, len - 2))) {
            return undouble(word.substring(0, len - 2));
        }
        if (word.endsWith("ly") && len > 5) {
            return word.substring(0, len - 2);
        }
        if (word.endsWith("s") && !word.endsWith("ss") && !word.endsWith("us") && !word.endsWith("is")) {
            return word.substring(0, len - 1);
        }
        return word;
    }

    private static boolean hasVowel(String text) {
        for (char c : text.toCharArray()) {
            if ("aeiou".indexOf(c) >= 0) {
                return true;
            }
        }
        return false;
    }

    /** "runn" -> "run", "submitt" -> "submit" (but "call" stays "call"). */
    private static String undouble(String word) {
        int len = word.length();
        if (len > 2 && word.charAt(len - 1) == word.charAt(len - 2)
                && "aeioulsz".indexOf(word.charAt(len - 1)) < 0) {
            return word.substring(0, len - 1);
        }
        return word;
    }

    /**
     * Edit distance: how many single-letter changes turn word A into word B
     * (insert, delete, change, or swap two neighbours). Used to fix typos.
     */
    public static int editDistance(String a, String b) {
        int[][] d = new int[a.length() + 1][b.length() + 1];
        for (int i = 0; i <= a.length(); i++) {
            d[i][0] = i;
        }
        for (int j = 0; j <= b.length(); j++) {
            d[0][j] = j;
        }
        for (int i = 1; i <= a.length(); i++) {
            for (int j = 1; j <= b.length(); j++) {
                int cost = a.charAt(i - 1) == b.charAt(j - 1) ? 0 : 1;
                d[i][j] = Math.min(Math.min(d[i - 1][j] + 1, d[i][j - 1] + 1), d[i - 1][j - 1] + cost);
                if (i > 1 && j > 1 && a.charAt(i - 1) == b.charAt(j - 2) && a.charAt(i - 2) == b.charAt(j - 1)) {
                    d[i][j] = Math.min(d[i][j], d[i - 2][j - 2] + 1);
                }
            }
        }
        return d[a.length()][b.length()];
    }
}