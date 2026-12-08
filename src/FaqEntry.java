import java.util.ArrayList;
import java.util.List;

/**
 * One topic the bot knows: a main question, other ways to ask it (alternatives),
 * a detailed answer, and the topic group it belongs to (e.g. "Java OOP").
 */
public class FaqEntry {

    private final String question;
    private final List<String> alternatives;
    private final String answer;
    private final String topic;

    public FaqEntry(String question, List<String> alternatives, String answer, String topic) {
        this.question = question;
        this.alternatives = new ArrayList<>(alternatives);
        this.answer = answer;
        this.topic = topic;
    }

    public String getQuestion() {
        return question;
    }

    public String getAnswer() {
        return answer;
    }

    public String getTopic() {
        return topic;
    }

    /** The main question followed by all alternative phrasings. */
    public List<String> getAllQuestions() {
        List<String> all = new ArrayList<>();
        all.add(question);
        all.addAll(alternatives);
        return all;
    }
}