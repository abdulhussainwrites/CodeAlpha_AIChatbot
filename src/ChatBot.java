import java.io.IOException;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Random;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * AlphaBot - the brain of the chatbot.
 *
 * For every message it tries, in this order:
 *   1. "teach:" command      -> learn a new question and answer
 *   2. Rule-based small talk -> greetings, thanks, jokes, time, the user's name...
 *   3. FAQ matching (NLP + TF-IDF + cosine similarity) -> answers from faqs.txt
 *   4. A friendly fallback when it does not know
 */
public class ChatBot {

    /** Score needed to answer with confidence. */
    private static final double CONFIDENT = 0.60;
    /** Score needed to offer a "did you mean" style answer. */
    private static final double UNSURE = 0.45;

    // ----- Small-talk patterns (they must match the WHOLE normalized message) -----
    private static final Pattern GREETING = Pattern.compile(
            "(hi+|hello+|hey+|hola|namaste|greetings|good (morning|afternoon|evening))( there| bot| alphabot| everyone)?");
    private static final Pattern HOW_ARE_YOU = Pattern.compile(
            "(how are you|how are u|how r u|hows it going|how is it going|whats up|sup|how do you do)( today| doing)?");
    private static final Pattern THANKS = Pattern.compile(".*\\b(thanks|thank you|thankyou|thx|ty)\\b.*");
    private static final Pattern BYE = Pattern.compile("(bye|goodbye|see you|see ya|cya|good night|exit|quit)( .*)?");
    private static final Pattern WHO_ARE_YOU = Pattern.compile(
            "(who are you|what are you|what is your name|whats your name|your name|are you a bot|are you human|"
                    + "are you an ai|are you a robot|are you real)");
    private static final Pattern WHO_MADE_YOU = Pattern.compile(
            "(who (made|created|built|developed|programmed) you|(who is|whos) your (creator|developer|maker|author))");
    private static final Pattern MY_NAME_IS = Pattern.compile("(my name is|call me|i am called|im called) (\\w+)");
    private static final Pattern WHATS_MY_NAME = Pattern.compile(
            "(what is my name|whats my name|do you know my name|who am i|do you remember my name)");
    private static final Pattern TIME = Pattern.compile(
            "(what time is it|what is the time|whats the time|current time|time now|tell me the time|time please|what time is it now)");
    private static final Pattern DATE = Pattern.compile(
            "(what day is it|what is the date|whats the date|todays date|what is todays date|what day is today|"
                    + "which day is today|current date|date today|today date|what is today)");
    private static final Pattern HELP = Pattern.compile(
            "(help|help me|what can you do|how can you help me|how can you help|commands|what do you do|menu)");
    private static final Pattern JOKE = Pattern.compile(".*\\b(joke|jokes|make me laugh)\\b.*");
    private static final Pattern TOPICS = Pattern.compile(
            "(topics|faq|faqs|list topics|list of topics|all topics|java topics|list java topics|what topics do you know|"
                    + "what do you know|what can i ask|what can i ask you|show topics|suggestions|examples|example questions|"
                    + "what can i learn|what can you explain|index)");
    private static final Pattern TEACH = Pattern.compile("(?is)^teach\\s*:\\s*(.+?)\\s*=>\\s*(.+)$");

    private static final String[] JOKES = {
            "Why do Java developers wear glasses? Because they don't C#!",
            "A SQL query walks into a bar, walks up to two tables and asks: \"Can I join you?\"",
            "There are 10 types of people: those who understand binary and those who don't.",
            "I would tell you a UDP joke, but you might not get it.",
            "Why did the programmer quit his job? Because he didn't get arrays (a raise)!"
    };

    private final KnowledgeBase knowledgeBase;
    private FaqMatcher matcher;
    private final Random random = new Random();

    private String userName = null;
    private double lastConfidence = -1; // -1 = the last reply was not an FAQ answer
    private List<String> lastRelated = new ArrayList<>();

    public ChatBot() {
        this.knowledgeBase = new KnowledgeBase();
        this.matcher = new FaqMatcher(knowledgeBase.getEntries());
    }

    public String getWelcomeMessage() {
        return "Hi! I'm AlphaBot, your CodeAlpha internship assistant.\n"
                + "I know " + knowledgeBase.getEntries().size() + " detailed topics: Java (basics, OOP, exceptions, "
                + "collections, advanced), the latest AI models, AI concepts, Git and the internship. "
                + "Type \"help\" to see what I can do, or just ask me anything!";
    }

    /** How sure the bot was about its last FAQ answer (0 to 1), or -1 if it was not an FAQ answer. */
    public double getLastConfidence() {
        return lastConfidence;
    }

    /** "You may also ask" questions linked to the last FAQ answer (empty for small talk). */
    public List<String> getLastRelated() {
        return lastRelated;
    }

    public int getKnowledgeSize() {
        return knowledgeBase.getEntries().size();
    }

    /** Takes the user's message and returns the bot's reply. */
    public String reply(String input) {
        lastConfidence = -1;
        lastRelated = new ArrayList<>();
        String text = input == null ? "" : input.trim();
        if (text.isEmpty()) {
            return "Please type something and I'll try to help.";
        }

        // 1. Teaching command
        Matcher teach = TEACH.matcher(text);
        if (teach.matches()) {
            return learn(teach.group(1).trim(), teach.group(2).trim());
        }

        // 2. Rule-based small talk
        String norm = TextProcessor.normalize(text);
        String small = smallTalk(norm);
        if (small != null) {
            return small;
        }

        // 3. FAQ matching with NLP
        return answerFromFaq(text);
    }

    // ---------- Step 1: learning ----------

    private String learn(String question, String answer) {
        if (TextProcessor.tokens(question).isEmpty() || answer.length() < 2) {
            return "I couldn't learn that. Use the format:  teach: your question => the answer";
        }
        try {
            knowledgeBase.add(question, answer);
            matcher = new FaqMatcher(knowledgeBase.getEntries()); // rebuild so the new entry is used
            return "Thanks! I learned a new answer for: \"" + question + "\"\nTry asking it now.";
        } catch (IOException e) {
            return "I learned it for now, but could not save it to the file: " + e.getMessage();
        }
    }

    // ---------- Step 2: small talk ----------

    private String smallTalk(String norm) {
        int words = norm.isEmpty() ? 0 : norm.split(" ").length;

        if (WHATS_MY_NAME.matcher(norm).matches()) {
            return userName == null
                    ? "I don't know your name yet. Tell me with: \"my name is ...\""
                    : "Your name is " + userName + "!";
        }
        Matcher nameMatch = MY_NAME_IS.matcher(norm);
        if (nameMatch.matches()) {
            String name = nameMatch.group(2);
            userName = name.substring(0, 1).toUpperCase() + name.substring(1);
            return "Nice to meet you, " + userName + "! How can I help you today?";
        }
        if (GREETING.matcher(norm).matches()) {
            String hello = pick("Hello", "Hi", "Hey");
            return hello + (userName != null ? " " + userName : "") + "! How can I help you today?";
        }
        if (HOW_ARE_YOU.matcher(norm).matches()) {
            return "I'm doing great, thanks for asking! Ready to answer your questions.";
        }
        if (words <= 5 && THANKS.matcher(norm).matches()) {
            return pick("You're welcome!", "Happy to help!", "Anytime! Ask me anything else.");
        }
        if (words <= 4 && BYE.matcher(norm).matches()) {
            return "Goodbye" + (userName != null ? ", " + userName : "") + "! Good luck with your internship tasks!";
        }
        if (WHO_MADE_YOU.matcher(norm).matches()) {
            return "I was built in Java as part of the CodeAlpha Java Programming internship (Task 3: AI Chatbot).";
        }
        if (WHO_ARE_YOU.matcher(norm).matches()) {
            return "I'm AlphaBot, a chatbot written in Java. I use NLP and TF-IDF to understand your questions "
                    + "and answer from my knowledge file.";
        }
        if (TIME.matcher(norm).matches()) {
            return "It's " + LocalTime.now().format(DateTimeFormatter.ofPattern("hh:mm a", Locale.ENGLISH)) + ".";
        }
        if (DATE.matcher(norm).matches()) {
            return "Today is " + LocalDate.now().format(DateTimeFormatter.ofPattern("EEEE, dd MMMM yyyy", Locale.ENGLISH)) + ".";
        }
        if (HELP.matcher(norm).matches()) {
            return helpText();
        }
        if (words <= 6 && JOKE.matcher(norm).matches()) {
            return JOKES[random.nextInt(JOKES.length)];
        }
        if (TOPICS.matcher(norm).matches()) {
            return exampleQuestions();
        }
        return null;
    }

    private String helpText() {
        return "Here's what I can do:\n"
                + "- Answer questions about the CodeAlpha Java internship (perks, tasks, certificate, submission)\n"
                + "- Explain Java in detail with code examples: basics, OOP, exceptions, collections, streams, threads, JDBC, Spring...\n"
                + "- Tell you about the latest AI models (GPT, Claude, Gemini, Grok, DeepSeek, open-weight models) and AI concepts (LLMs, RAG, agents...)\n"
                + "- Help with Git and GitHub\n"
                + "- Chat a little: greetings, jokes, the time and date, remember your name\n"
                + "- Learn new answers: teach: question => answer\n"
                + "Type \"topics\" for example questions.";
    }

    private String exampleQuestions() {
        StringBuilder sb = new StringBuilder("**Here is what I know (" + knowledgeBase.getEntries().size()
                + " topics):**\n");
        for (java.util.Map.Entry<String, Integer> e : knowledgeBase.getTopicCounts().entrySet()) {
            sb.append("- ").append(e.getKey()).append(": ").append(e.getValue()).append(" topics\n");
        }

        List<FaqEntry> all = new ArrayList<>(knowledgeBase.getEntries());
        Collections.shuffle(all, random);
        sb.append("\nYou could ask me things like:\n");
        for (int i = 0; i < Math.min(6, all.size()); i++) {
            sb.append("- ").append(all.get(i).getQuestion()).append("\n");
        }
        return sb.toString().trim();
    }

    // ---------- Step 3: FAQ matching ----------

    private String answerFromFaq(String text) {
        FaqMatcher.Match match = matcher.findBest(text);

        if (match != null && match.score >= CONFIDENT) {
            lastConfidence = match.score;
            lastRelated = matcher.getRelatedQuestions(match.entry);
            return match.entry.getAnswer();
        }
        if (match != null && match.score >= UNSURE) {
            lastConfidence = match.score;
            lastRelated = matcher.getRelatedQuestions(match.entry);
            return "I'm not completely sure, but I think you're asking: \"" + match.entry.getQuestion() + "\"\n\n"
                    + match.entry.getAnswer();
        }
        return pick(
                "Sorry, I don't know that yet. You can teach me with:\nteach: your question => the answer",
                "Hmm, I don't have an answer for that. Try rephrasing, type \"topics\" for ideas, or teach me with:\n"
                        + "teach: your question => the answer");
    }

    private String pick(String... options) {
        return options[random.nextInt(options.length)];
    }
}