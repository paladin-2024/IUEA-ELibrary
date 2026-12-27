package app.usomi.chat;

import app.usomi.book.Book;
import app.usomi.book.BookRepository;
import app.usomi.common.ApiException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Port of chat.controller.js: per-book chat history (last 100 kept, last 20 sent as context). */
@Service
public class ChatService {
  public static final String GENERAL_BOOK_ID = "__general__";

  private final ChatSessionRepository sessions;
  private final BookRepository books;
  private final GeminiClient gemini;

  public ChatService(ChatSessionRepository sessions, BookRepository books, GeminiClient gemini) {
    this.sessions = sessions;
    this.books = books;
    this.gemini = gemini;
  }

  public record Context(Book book, List<GeminiClient.Msg> history) {}

  @Transactional(readOnly = true)
  public Context context(String userId, String bookId) {
    if (GENERAL_BOOK_ID.equals(bookId)) return new Context(null, List.of());
    Book book = books.findById(bookId).orElseThrow(() -> ApiException.notFound("Book not found."));
    List<Map<String, Object>> msgs = sessions.findByUserIdAndBookId(userId, bookId).map(s -> s.messages).orElse(List.of());
    List<GeminiClient.Msg> history = new ArrayList<>();
    for (Map<String, Object> m : msgs.subList(Math.max(0, msgs.size() - 20), msgs.size())) {
      history.add(new GeminiClient.Msg(String.valueOf(m.get("role")), String.valueOf(m.get("content"))));
    }
    return new Context(book, history);
  }

  public String reply(String userId, String bookId, String message, String language, String chapter) {
    Context ctx = context(userId, bookId);
    String reply = gemini.reply(withUser(ctx.history(), message), systemPrompt(ctx.book(), chapter, language));
    if (ctx.book() != null) append(userId, bookId, message, reply, language);
    return reply;
  }

  public void stream(String userId, String bookId, String message, String language, String chapter, Consumer<String> onChunk) {
    Context ctx = context(userId, bookId);
    StringBuilder full = new StringBuilder();
    gemini.stream(withUser(ctx.history(), message), systemPrompt(ctx.book(), chapter, language), chunk -> {
      full.append(chunk);
      onChunk.accept(chunk);
    });
    if (ctx.book() != null) append(userId, bookId, message, full.toString(), language);
  }

  @Transactional
  public void append(String userId, String bookId, String message, String reply, String language) {
    ChatSession s = sessions.findByUserIdAndBookId(userId, bookId).orElseGet(() -> {
      ChatSession ns = new ChatSession();
      ns.userId = userId;
      ns.bookId = bookId;
      ns.language = language;
      return ns;
    });
    List<Map<String, Object>> msgs = new ArrayList<>(s.messages);
    msgs.add(entry("user", message, language));
    msgs.add(entry("assistant", reply, language));
    if (msgs.size() > 100) msgs = new ArrayList<>(msgs.subList(msgs.size() - 100, msgs.size()));
    s.messages = msgs;
    sessions.save(s);
  }

  @Transactional(readOnly = true)
  public List<Map<String, Object>> history(String userId, String bookId) {
    if (GENERAL_BOOK_ID.equals(bookId)) return List.of();
    List<Map<String, Object>> msgs = sessions.findByUserIdAndBookId(userId, bookId).map(s -> s.messages).orElse(List.of());
    return msgs.subList(Math.max(0, msgs.size() - 50), msgs.size());
  }

  @Transactional
  public void clear(String userId, String bookId) {
    if (GENERAL_BOOK_ID.equals(bookId)) return;
    sessions.findByUserIdAndBookId(userId, bookId).ifPresent(s -> {
      s.messages = new ArrayList<>();
      sessions.save(s);
    });
  }

  static String systemPrompt(Book book, String chapter, String language) {
    String lang = language == null || language.isBlank() ? "English" : language;
    if (book == null) {
      return """
          You are Usomi, the AI reading companion inside the Usomi digital library, built for university students in East Africa.
          You help students and staff find books, understand the app's features, answer academic questions and support research.
          Respond ONLY in %s.
          Be concise, warm and professional. Do not fabricate information. Keep responses under 300 words.""".formatted(lang);
    }
    String excerpt = chapter == null || chapter.isBlank() ? null : chapter.trim().substring(0, Math.min(3000, chapter.trim().length()));
    String faculty = book.faculty == null || book.faculty.isEmpty() ? "General" : String.join(", ", book.faculty);
    return """
        You are Usomi, the AI reading companion inside the Usomi digital library, built for university students in East Africa.
        Book: "%s" by %s
        Faculty: %s
        %sAnswer questions about this book using the page content above as your primary source.
        If the page content does not contain the answer, use your knowledge of the book but say so clearly.
        Respond ONLY in %s.
        Be concise, academic and helpful. Do not fabricate information. Keep responses under 300 words."""
        .formatted(book.title, book.author, faculty,
            excerpt == null ? "" : "Current page content:\n\"\"\"\n" + excerpt + "\n\"\"\"\n", lang);
  }

  private static List<GeminiClient.Msg> withUser(List<GeminiClient.Msg> history, String message) {
    List<GeminiClient.Msg> all = new ArrayList<>(history);
    all.add(new GeminiClient.Msg("user", message));
    return all;
  }

  private static Map<String, Object> entry(String role, String content, String language) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("role", role);
    m.put("content", content);
    m.put("language", language);
    m.put("timestamp", Instant.now().toString());
    return m;
  }
}
