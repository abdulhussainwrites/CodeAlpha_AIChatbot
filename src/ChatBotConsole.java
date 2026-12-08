import java.util.Scanner;

/**
 * AlphaBot - console version. Type "exit" or "quit" to leave.
 * Run the GUI version with: java ChatBotGUI
 */
public class ChatBotConsole {

    public static void main(String[] args) {
        ChatBot bot = new ChatBot();
        @SuppressWarnings("resource")
        Scanner scanner = new Scanner(System.in);

        System.out.println("=========================================");
        System.out.println("   ALPHABOT - CodeAlpha AI Chatbot");
        System.out.println("=========================================");
        System.out.println("AlphaBot: " + bot.getWelcomeMessage());
        System.out.println("(type 'exit' to quit)\n");

        while (true) {
            System.out.print("You: ");
            if (!scanner.hasNextLine()) {
                break;
            }
            String input = scanner.nextLine().trim();

            String lower = input.toLowerCase();
            boolean wantsToLeave = lower.equals("exit") || lower.equals("quit") || lower.equals("bye");

            String reply = bot.reply(input);
            System.out.println("AlphaBot: " + reply);
            if (!bot.getLastRelated().isEmpty()) {
                System.out.println("\n  You may also ask:");
                for (String related : bot.getLastRelated()) {
                    System.out.println("   -> " + related);
                }
            }
            System.out.println();

            if (wantsToLeave) {
                break;
            }
        }
    }
}