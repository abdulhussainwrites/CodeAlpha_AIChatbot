# CodeAlpha_AIChatbot

**AlphaBot** - an AI chatbot written in pure Java with a chat-style Swing GUI and a console mode.
Built as **Task 3** of the CodeAlpha Java Programming Internship.

![AlphaBot explaining polymorphism](screenshots/AlphaBot_Glimpse.png)
![AlphaBot answering about the latest AI models](screenshots/chat-ai-models.png)

## What it does
- Explains **Java concepts in detail** with code examples: basics, OOP, exceptions, collections, generics, lambdas, streams, multithreading, file I/O, JDBC, Spring, Hibernate, Maven, JUnit, design patterns, memory/GC, modern Java and more (82 Java topics)
- Covers **data structures and algorithms**, **databases and SQL**, **Git and GitHub**
- Knows the **latest AI models** (OpenAI, Anthropic, Google, xAI, Meta, DeepSeek, open-weight models; snapshot December 2026) and **AI concepts** (LLMs, transformers, RAG, agents, MCP, prompt engineering...)
- Answers CodeAlpha internship questions (perks, tasks, certificate, submission)
- Understands differently worded questions and typos ("polymorphsim" -> "polymorphism")
- Shows a **match confidence** and clickable **"You may also ask"** suggestions
- Rule-based small talk: greetings, jokes, time/date, remembers your name
- **Learns new answers while chatting** (`teach: question => answer`)
- Rich chat window: chat bubbles, code blocks, bold text, quick-question buttons, "typing..." effect

Total knowledge: **147 detailed topics**.

## How it works (NLP + machine learning logic)
1. **Preprocessing (NLP):** lowercase -> remove punctuation -> tokenization -> filler-word removal -> synonyms -> stemming
2. **Typo correction:** unknown words are replaced by the closest known word using edit distance
3. **TF-IDF vectors:** every known question phrasing and the user's question become weighted keyword vectors (rare words count more)
4. **Cosine similarity:** the most similar stored question wins; its score is the confidence
5. **Decision:** high score -> answer, medium -> "I think you're asking...", low -> ask the user to teach me
6. **Related topics:** whole entries (questions + answers) are compared to suggest follow-up questions
7. **Rules** (regular expressions) handle small talk before the FAQ matching runs

AlphaBot is a *retrieval-based* bot: it finds the best human-written answer, it does not generate text like ChatGPT.

## The knowledge base
Every `.txt` file in the `knowledge/` folder is one topic group. Entry format:
```
Q: What is encapsulation?
ALT: explain data hiding
ALT: what are getters and setters
A:
The detailed answer, over many lines.
Code blocks and **bold** text are supported.
===
```
- `Q:` main question, `ALT:` other ways people might ask it (more ALT lines = smarter bot)
- `A:` the answer until the `===` line
- Add your own files or edit existing ones, then restart the bot.

**Teach the bot while chatting:**
```
teach: what is the capital of india => The capital of India is New Delhi.
```
Taught answers are saved to `knowledge/taught.txt`.

**Keeping AI model information current:** the AI model facts are a snapshot from early December 2026 and change fast.
Edit `knowledge/ai-models.txt` when new models appear.

## Project Structure
```
CodeAlpha_AIChatbot/
├── src/
│   ├── ChatBotGUI.java       # Swing chat window
│   ├── ChatBotConsole.java   # console version
│   ├── ChatBot.java          # the brain: small talk + FAQ answers + teaching
│   ├── FaqMatcher.java       # TF-IDF + cosine similarity + typo correction + related topics
│   ├── TextProcessor.java    # tokenizer, stop words, synonyms, stemmer, edit distance
│   ├── KnowledgeBase.java    # loads/saves the knowledge/ folder
│   └── FaqEntry.java         # one topic: questions, answer, topic group
├── knowledge/                # the bot's training data (one .txt file per topic group)
├── screenshots/
├── .gitignore
└── README.md
```

## How to Run
Requires JDK 8 or higher. Run the commands from the `src` folder so the bot can find the `knowledge` folder above it.

```bash
cd src
javac *.java

# GUI version
java ChatBotGUI

# Console version
java ChatBotConsole
```

## Try asking
- "Explain polymorphism in detail" / "difference between abstract class and interface"
- "How does HashMap work internally?" / "What is the Stream API?"
- "What is garbage collection?" / "What are generics?"
- "What are the latest AI models?" / "best AI model for coding" / "What is RAG?"
- "How do I submit my task?" / type `topics` to see everything I know

## Concepts Used
- Natural Language Processing: tokenization, stop words, stemming, synonyms, edit distance
- TF-IDF and cosine similarity (retrieval-based machine learning)
- Regular expressions for rule-based intents
- File I/O for the knowledge base
- Java Swing (custom painted chat bubbles, HTML rendering, timers)

## Author
Abdulhussain (abdulhussainwrites) - CodeAlpha Java Programming Intern
