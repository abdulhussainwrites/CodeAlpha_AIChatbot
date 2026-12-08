import javax.swing.BorderFactory;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollBar;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.ScrollPaneConstants;
import javax.swing.SwingConstants;
import javax.swing.SwingUtilities;
import javax.swing.Timer;
import javax.swing.UIManager;
import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Cursor;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.RenderingHints;
import java.util.ArrayList;
import java.util.List;

/**
 * AlphaBot - chat window built with Java Swing.
 * Your messages appear on the right (blue), the bot's replies on the left (grey).
 * Long answers show code blocks, bold text and clickable "You may also ask" suggestions.
 */
public class ChatBotGUI extends JFrame {

    private static final int MAX_TEXT_WIDTH = 520;          // bubbles wrap after this many pixels
    private static final Color USER_COLOR = new Color(0, 120, 215);
    private static final Color BOT_COLOR = new Color(233, 236, 241);
    private static final Color HEADER_COLOR = new Color(25, 60, 110);
    private static final Color LINK_COLOR = new Color(0, 100, 200);

    private final ChatBot bot = new ChatBot();

    private final JPanel messagesPanel = new JPanel();
    private final JScrollPane scrollPane;
    private final JTextField inputField = new JTextField();

    public ChatBotGUI() {
        super("AlphaBot - CodeAlpha AI Chatbot");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setSize(780, 800);
        setMinimumSize(new Dimension(600, 520));
        setLocationRelativeTo(null);
        setLayout(new BorderLayout());

        add(buildHeader(), BorderLayout.NORTH);

        // The chat area: a vertical stack of message rows inside a scroll pane
        messagesPanel.setLayout(new BoxLayout(messagesPanel, BoxLayout.Y_AXIS));
        messagesPanel.setBackground(Color.WHITE);
        messagesPanel.setBorder(BorderFactory.createEmptyBorder(10, 5, 10, 5));

        JPanel container = new JPanel(new BorderLayout()); // keeps messages at the top
        container.setBackground(Color.WHITE);
        container.add(messagesPanel, BorderLayout.NORTH);

        scrollPane = new JScrollPane(container);
        scrollPane.setBorder(null);
        scrollPane.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        scrollPane.getVerticalScrollBar().setUnitIncrement(20);
        add(scrollPane, BorderLayout.CENTER);

        add(buildBottomPanel(), BorderLayout.SOUTH);

        addMessage(bot.getWelcomeMessage(), false, -1, new ArrayList<String>());
        inputField.requestFocusInWindow();
    }

    // ---------- Building the screen ----------

    private JPanel buildHeader() {
        JPanel header = new JPanel();
        header.setLayout(new BoxLayout(header, BoxLayout.Y_AXIS));
        header.setBackground(HEADER_COLOR);
        header.setBorder(BorderFactory.createEmptyBorder(12, 16, 12, 16));

        JLabel title = new JLabel("AlphaBot");
        title.setFont(new Font("SansSerif", Font.BOLD, 22));
        title.setForeground(Color.WHITE);

        JLabel subtitle = new JLabel("Java concepts in detail  |  Latest AI models  |  CodeAlpha internship help");
        subtitle.setFont(new Font("SansSerif", Font.PLAIN, 12));
        subtitle.setForeground(new Color(200, 215, 240));

        header.add(title);
        header.add(subtitle);
        return header;
    }

    private JPanel buildBottomPanel() {
        JPanel bottom = new JPanel(new BorderLayout(6, 6));
        bottom.setBorder(BorderFactory.createEmptyBorder(8, 10, 10, 10));

        // Quick-question buttons
        JPanel chips = new JPanel(new FlowLayout(FlowLayout.LEFT, 6, 0));
        chips.add(chip("Java topics", "topics"));
        chips.add(chip("Latest AI models", "What are the latest AI models?"));
        chips.add(chip("Explain OOP", "What is OOP in Java?"));
        chips.add(chip("Collections", "What is the Java Collections Framework?"));
        chips.add(chip("Perks", "What are the internship perks?"));
        chips.add(chip("Joke", "Tell me a joke"));
        bottom.add(chips, BorderLayout.NORTH);

        inputField.setFont(new Font("SansSerif", Font.PLAIN, 14));
        inputField.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createLineBorder(new Color(190, 190, 190)),
                BorderFactory.createEmptyBorder(6, 8, 6, 8)));
        inputField.addActionListener(e -> send(inputField.getText()));
        bottom.add(inputField, BorderLayout.CENTER);

        JButton sendButton = new JButton("Send");
        sendButton.addActionListener(e -> send(inputField.getText()));
        bottom.add(sendButton, BorderLayout.EAST);
        return bottom;
    }

    private JButton chip(String label, String message) {
        JButton button = new JButton(label);
        button.setFont(new Font("SansSerif", Font.PLAIN, 12));
        button.setFocusable(false);
        button.addActionListener(e -> send(message));
        return button;
    }

    // ---------- Chatting ----------

    /** Sends a message: shows it, then shows "typing..." and finally the bot's reply. */
    public void send(String text) {
        String message = text.trim();
        if (message.isEmpty()) {
            return;
        }
        inputField.setText("");
        addMessage(message, true, -1, new ArrayList<String>());

        // Ask the bot right away, but show the answer after a short "typing" pause
        final String reply = bot.reply(message);
        final double confidence = bot.getLastConfidence();
        final List<String> related = new ArrayList<>(bot.getLastRelated());

        final JPanel typingRow = addMessage("...", false, -1, new ArrayList<String>());
        Timer timer = new Timer(500, e -> {
            messagesPanel.remove(typingRow);
            addMessage(reply, false, confidence, related);
        });
        timer.setRepeats(false);
        timer.start();
    }

    /** Adds one chat bubble and returns its row (so the "typing..." row can be removed later). */
    private JPanel addMessage(String text, boolean fromUser, double confidence, List<String> related) {
        JPanel row = new JPanel(new FlowLayout(fromUser ? FlowLayout.RIGHT : FlowLayout.LEFT, 10, 3));
        row.setOpaque(false);

        JPanel column = new JPanel();
        column.setLayout(new BoxLayout(column, BoxLayout.Y_AXIS));
        column.setOpaque(false);

        BubblePanel bubble = new BubblePanel(makeLabel(text, fromUser), fromUser ? USER_COLOR : BOT_COLOR);
        bubble.setAlignmentX(fromUser ? JPanel.RIGHT_ALIGNMENT : JPanel.LEFT_ALIGNMENT);
        column.add(bubble);

        if (!fromUser) {
            // Small caption showing how sure the bot was about an FAQ answer
            if (confidence >= 0) {
                JLabel caption = new JLabel("  Match confidence: " + Math.round(confidence * 100) + "%");
                caption.setFont(new Font("SansSerif", Font.PLAIN, 11));
                caption.setForeground(new Color(130, 130, 130));
                caption.setAlignmentX(JPanel.LEFT_ALIGNMENT);
                column.add(caption);
            }
            // Clickable "you may also ask" suggestions
            if (!related.isEmpty()) {
                JLabel hint = new JLabel("  You may also ask:");
                hint.setFont(new Font("SansSerif", Font.PLAIN, 11));
                hint.setForeground(new Color(130, 130, 130));
                hint.setAlignmentX(JPanel.LEFT_ALIGNMENT);
                column.add(hint);
                for (String question : related) {
                    column.add(linkButton(question));
                }
            }
        }

        row.add(column);
        messagesPanel.add(row);
        messagesPanel.revalidate();
        messagesPanel.repaint();

        if (fromUser) {
            scrollToBottom();
        } else {
            scrollToMessage(row);
        }
        return row;
    }

    private JButton linkButton(String question) {
        JButton button = new JButton("\u2192 " + question);
        button.setFont(new Font("SansSerif", Font.PLAIN, 12));
        button.setForeground(LINK_COLOR);
        button.setBorderPainted(false);
        button.setContentAreaFilled(false);
        button.setFocusPainted(false);
        button.setHorizontalAlignment(SwingConstants.LEFT);
        button.setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        button.setAlignmentX(JPanel.LEFT_ALIGNMENT);
        button.addActionListener(e -> send(question));
        return button;
    }

    private JLabel makeLabel(String text, boolean fromUser) {
        String html = fromUser ? escapeHtml(text).replace("\n", "<br>") : toRichHtml(text);
        JLabel label = new JLabel("<html>" + html + "</html>");
        label.setFont(new Font("SansSerif", Font.PLAIN, 14));
        label.setForeground(fromUser ? Color.WHITE : new Color(30, 30, 30));

        // Long messages get a fixed width so the text wraps; short ones stay compact
        if (label.getPreferredSize().width > MAX_TEXT_WIDTH) {
            label.setText("<html><body style='width:" + MAX_TEXT_WIDTH + "px'>" + html + "</body></html>");
        }
        return label;
    }

    /**
     * Turns the bot's answer into HTML: ``` code blocks``` get a grey monospaced box,
     * **text** becomes bold and `text` becomes monospaced.
     */
    private static String toRichHtml(String text) {
        StringBuilder html = new StringBuilder();
        boolean inCode = false;
        String[] lines = text.split("\n", -1);

        for (int i = 0; i < lines.length; i++) {
            String line = lines[i];

            if (line.trim().startsWith("```")) {
                if (!inCode) {
                    html.append("<table bgcolor='#dfe4ec' cellpadding='6' cellspacing='0'><tr><td>")
                            .append("<pre><font face='Monospaced' size='3' color='#1b2a41'>");
                    inCode = true;
                } else {
                    html.append("</font></pre></td></tr></table>");
                    inCode = false;
                }
                continue;
            }

            if (inCode) {
                html.append(escapeHtml(line)).append("\n");
                continue;
            }

            String formatted = escapeHtml(line);
            formatted = formatted.replaceAll("\\*\\*(.+?)\\*\\*", "<b>$1</b>");
            formatted = formatted.replaceAll("`([^`]+)`", "<font face='Monospaced'>$1</font>");
            html.append(formatted);

            boolean nextIsCodeStart = i + 1 < lines.length && lines[i + 1].trim().startsWith("```");
            boolean previousWasCodeEnd = i > 0 && lines[i - 1].trim().equals("```");
            if (i < lines.length - 1 && !nextIsCodeStart) {
                html.append("<br>");
            }
            if (previousWasCodeEnd && formatted.isEmpty()) {
                continue;
            }
        }
        if (inCode) {
            html.append("</font></pre></td></tr></table>");
        }
        return html.toString();
    }

    private static String escapeHtml(String text) {
        return text.replace("&", "&amp;")
                .replace("<", "&lt;")
                .replace(">", "&gt;");
    }

    // ---------- Scrolling ----------

    private void scrollToBottom() {
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> {
            JScrollBar bar = scrollPane.getVerticalScrollBar();
            bar.setValue(bar.getMaximum());
        }));
    }

    /** Short messages: scroll to the bottom. Tall answers: scroll so the START of the answer is visible. */
    private void scrollToMessage(JPanel row) {
        SwingUtilities.invokeLater(() -> SwingUtilities.invokeLater(() -> {
            JScrollBar bar = scrollPane.getVerticalScrollBar();
            int viewportHeight = scrollPane.getViewport().getHeight();
            if (row.getHeight() > viewportHeight - 40) {
                bar.setValue(Math.max(0, row.getY() - 5));
            } else {
                bar.setValue(bar.getMaximum());
            }
        }));
    }

    // ---------- A rounded chat bubble ----------

    private static class BubblePanel extends JPanel {
        private final Color color;

        BubblePanel(JLabel label, Color color) {
            this.color = color;
            setOpaque(false);
            setLayout(new BorderLayout());
            setBorder(BorderFactory.createEmptyBorder(8, 12, 8, 12));
            add(label, BorderLayout.CENTER);
        }

        @Override
        protected void paintComponent(Graphics g) {
            Graphics2D g2 = (Graphics2D) g.create();
            g2.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
            g2.setColor(color);
            g2.fillRoundRect(0, 0, getWidth(), getHeight(), 20, 20);
            g2.dispose();
            super.paintComponent(g);
        }
    }

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
        } catch (Exception ignored) {
            // fall back to the default look
        }
        SwingUtilities.invokeLater(() -> new ChatBotGUI().setVisible(true));
    }
}