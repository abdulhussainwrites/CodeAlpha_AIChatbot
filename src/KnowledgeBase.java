import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardOpenOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The bot's "training data": every .txt file inside the knowledge/ folder.
 * Each file is one topic group (java-oop.txt -> "Java OOP", ai-models.txt -> "AI Models").
 *
 * Entry format inside a file:
 *
 *   Q: What is encapsulation?
 *   ALT: explain data hiding            (optional - other ways to ask the same thing)
 *   ALT: what is encapsulation in java
 *   A:
 *   ...the detailed answer, many lines, code blocks allowed...
 *   ===
 *
 * Lines before "A:" that start with # are comments. Taught answers go to taught.txt.
 */
public class KnowledgeBase {

    private static final String[] SEARCH_DIRS = {"knowledge", "../knowledge"};
    private static final String TAUGHT_FILE = "taught.txt";
    private static final String END_OF_ENTRY = "===";

    private final List<FaqEntry> entries = new ArrayList<>();
    private Path directory;

    public KnowledgeBase() {
        directory = findDirectory();
        if (directory == null) {
            directory = Paths.get("knowledge");
            createStarterFile();
        }
        loadAll();
    }

    private Path findDirectory() {
        for (String candidate : SEARCH_DIRS) {
            Path path = Paths.get(candidate);
            if (Files.isDirectory(path)) {
                return path;
            }
        }
        return null;
    }

    private void createStarterFile() {
        try {
            Files.createDirectories(directory);
            String starter = "# Starter knowledge file\nQ: What is your name?\nALT: who are you\nA:\nI am AlphaBot, a chatbot built in Java.\n"
                    + END_OF_ENTRY + "\n";
            Files.write(directory.resolve("starter.txt"), starter.getBytes(StandardCharsets.UTF_8));
            System.out.println("knowledge folder not found - created a starter one at " + directory.toAbsolutePath());
        } catch (IOException e) {
            System.out.println("Could not create the knowledge folder: " + e.getMessage());
        }
    }

    private void loadAll() {
        try (Stream<Path> files = Files.list(directory)) {
            List<Path> txtFiles = files
                    .filter(p -> p.getFileName().toString().endsWith(".txt"))
                    .sorted()
                    .collect(Collectors.toList());
            for (Path file : txtFiles) {
                parseFile(file);
            }
        } catch (IOException e) {
            System.out.println("Could not read the knowledge folder: " + e.getMessage());
        }
    }

    private void parseFile(Path file) throws IOException {
        String topic = topicName(file.getFileName().toString());
        String question = null;
        List<String> alternatives = new ArrayList<>();
        List<String> answerLines = new ArrayList<>();
        boolean inAnswer = false;

        for (String raw : Files.readAllLines(file, StandardCharsets.UTF_8)) {
            String line = raw.replace("\uFEFF", "");
            String trimmed = line.trim();

            if (!inAnswer) {
                if (trimmed.startsWith("Q:")) {
                    question = trimmed.substring(2).trim();
                    alternatives = new ArrayList<>();
                    answerLines = new ArrayList<>();
                } else if (trimmed.startsWith("ALT:") && question != null) {
                    String alt = trimmed.substring(4).trim();
                    if (!alt.isEmpty()) {
                        alternatives.add(alt);
                    }
                } else if (trimmed.equals("A:") && question != null) {
                    inAnswer = true;
                }
                // anything else (comments, blank lines) is ignored
            } else if (trimmed.equals(END_OF_ENTRY)) {
                addEntry(question, alternatives, answerLines, topic);
                question = null;
                inAnswer = false;
            } else {
                answerLines.add(stripTrailingSpaces(line));
            }
        }
        if (inAnswer) { // file ended without a closing ===
            addEntry(question, alternatives, answerLines, topic);
        }
    }

    private void addEntry(String question, List<String> alternatives, List<String> answerLines, String topic) {
        String answer = String.join("\n", answerLines).trim();
        if (question != null && !question.isEmpty() && !answer.isEmpty()) {
            entries.add(new FaqEntry(question, alternatives, answer, topic));
        }
    }

    private static String stripTrailingSpaces(String line) {
        int end = line.length();
        while (end > 0 && Character.isWhitespace(line.charAt(end - 1))) {
            end--;
        }
        return line.substring(0, end);
    }

    /** "java-oop.txt" -> "Java OOP", "git-and-github.txt" -> "Git and GitHub". */
    private static String topicName(String fileName) {
        String base = fileName.substring(0, fileName.length() - 4).replace('-', ' ').replace('_', ' ');
        StringBuilder name = new StringBuilder();
        for (String word : base.split(" ")) {
            if (word.isEmpty()) {
                continue;
            }
            if (word.equals("and")) {
                name.append(word);
            } else if (word.equals("git")) {
                name.append("Git");
            } else if (word.equals("github")) {
                name.append("GitHub");
            } else if (word.length() <= 3) {
                name.append(word.toUpperCase());
            } else {
                name.append(Character.toUpperCase(word.charAt(0))).append(word.substring(1));
            }
            name.append(' ');
        }
        return name.toString().trim();
    }

    public List<FaqEntry> getEntries() {
        return entries;
    }

    public Path getDirectory() {
        return directory;
    }

    /** How many entries each topic group has, in the order the files are loaded. */
    public Map<String, Integer> getTopicCounts() {
        Map<String, Integer> counts = new LinkedHashMap<>();
        for (FaqEntry entry : entries) {
            counts.merge(entry.getTopic(), 1, Integer::sum);
        }
        return counts;
    }

    /** Adds a new Q&A pair in memory and saves it to knowledge/taught.txt. */
    public void add(String question, String answer) throws IOException {
        String cleanQuestion = question.replace("\n", " ").trim();
        String cleanAnswer = answer.replace("\r", "").trim();

        String block = System.lineSeparator() + "Q: " + cleanQuestion + System.lineSeparator()
                + "A:" + System.lineSeparator() + cleanAnswer + System.lineSeparator()
                + END_OF_ENTRY + System.lineSeparator();
        Files.createDirectories(directory);
        Files.write(directory.resolve(TAUGHT_FILE), block.getBytes(StandardCharsets.UTF_8),
                StandardOpenOption.CREATE, StandardOpenOption.APPEND);

        entries.add(new FaqEntry(cleanQuestion, Collections.<String>emptyList(), cleanAnswer, "Taught"));
    }
}