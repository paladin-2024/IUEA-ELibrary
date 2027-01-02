package app.usomi.progress;

import app.usomi.book.Book;
import app.usomi.book.BookService;
import app.usomi.common.Strings;
import app.usomi.common.Validation;
import app.usomi.user.User;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class ProgressController {
  private final UserProgressRepository progress;
  private final BookService books;
  private final StreakService streaks;

  public ProgressController(UserProgressRepository progress, BookService books, StreakService streaks) {
    this.progress = progress;
    this.books = books;
    this.streaks = streaks;
  }

  @GetMapping("/api/progress")
  @Transactional(readOnly = true)
  public Map<String, Object> all(@AuthenticationPrincipal User user) {
    List<UserProgress> rows = progress.findAllForUser(user.id, PageRequest.of(0, 500));
    Map<String, Book> byId = books.byId(rows.stream().map(r -> r.bookId).toList());
    List<Map<String, Object>> out = new ArrayList<>();
    for (UserProgress p : rows) {
      Map<String, Object> m = toMap(p);
      Book b = byId.get(p.bookId);
      m.put("book", b == null ? null : b.pick("id", "title", "author", "coverUrl", "category", "fileFormat", "fileUrl", "gutenbergId"));
      out.add(m);
    }
    return Map.of("progress", out);
  }

  @GetMapping("/api/progress/{bookId}")
  public Map<String, Object> load(@AuthenticationPrincipal User user, @PathVariable String bookId) {
    Map<String, Object> out = new HashMap<>();
    out.put("progress", progress.findByUserIdAndBookId(user.id, bookId).orElse(null));
    return out;
  }

  @PutMapping("/api/progress/{bookId}")
  @Transactional
  public Map<String, Object> save(@AuthenticationPrincipal User user, @PathVariable String bookId,
      @RequestBody Map<String, Object> body) {
    Validation v = new Validation();
    UserProgress p = progress.findByUserIdAndBookId(user.id, bookId).orElseGet(() -> {
      UserProgress np = new UserProgress();
      np.userId = user.id;
      np.bookId = bookId;
      return np;
    });
    p.lastReadAt = Instant.now();

    if (body.get("currentPage") != null) {
      Integer page = Strings.toInt(body.get("currentPage"));
      if (page == null || page < 0) v.add("currentPage", "currentPage must be a non-negative integer.");
      else p.currentPage = page;
    }
    if (body.containsKey("currentCfi")) p.currentCfi = Strings.str(body.get("currentCfi"));
    // The reader sends an int, older clients a string: accept both (Express rejected ints with a 400).
    if (body.get("currentChapter") != null) {
      Integer ch = Strings.toInt(body.get("currentChapter"));
      if (ch != null) p.currentChapter = ch;
    }
    if (body.get("readingLanguage") != null) p.readingLanguage = body.get("readingLanguage").toString();
    if (body.get("device") != null) p.lastDevice = body.get("device").toString();
    if (body.containsKey("highlights")) {
      if (!(body.get("highlights") instanceof List<?> list)) v.add("highlights", "Expected array.");
      else p.highlights = withIds(list);
    }
    if (body.containsKey("bookmarks")) {
      if (!(body.get("bookmarks") instanceof List<?> list)) v.add("bookmarks", "Expected array.");
      else p.bookmarks = bookmarkPages(list);
    }
    Double pct = Strings.toDouble(body.get("percentComplete"));
    if (body.get("percentComplete") != null) {
      if (pct == null || pct < 0 || pct > 100) v.add("percentComplete", "percentComplete must be between 0 and 100.");
      else {
        p.percentComplete = pct;
        if (pct >= 100) p.isCompleted = true;
      }
    }
    Double minutes = Strings.toDouble(body.get("minutesRead"));
    if (minutes != null && minutes < 0) v.add("minutesRead", "minutesRead must be >= 0.");
    v.throwIfAny();
    int mins = minutes == null ? 0 : (int) Math.floor(minutes);
    if (mins > 0) p.totalReadingMinutes += mins;

    p = progress.saveAndFlush(p); // flush so createdAt is set (speed_reader badge needs it)
    progress.logReading(user.id, bookId);
    boolean completed = pct != null && pct >= 100;
    String lang = Strings.orDefault(p.readingLanguage, "English");
    Instant started = p.createdAt;
    // After commit, so the badge counts see this save.
    TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
      @Override
      public void afterCommit() {
        streaks.record(user.id, mins, completed, lang, started);
      }
    });
    return Map.of("progress", p);
  }

  private static List<Map<String, Object>> withIds(List<?> list) {
    List<Map<String, Object>> out = new ArrayList<>();
    for (Object o : list) {
      if (!(o instanceof Map<?, ?> raw)) continue;
      Map<String, Object> h = new LinkedHashMap<>();
      raw.forEach((k, val) -> h.put(String.valueOf(k), val));
      if (h.get("_id") == null && h.get("id") == null) h.put("id", UUID.randomUUID().toString());
      out.add(h);
    }
    return out;
  }

  /** The column is int[]: keep numbers, or the page/index of bookmark objects. */
  private static List<Integer> bookmarkPages(List<?> list) {
    List<Integer> out = new ArrayList<>();
    for (Object o : list) {
      Integer page = o instanceof Map<?, ?> m
          ? Strings.toInt(m.get("page") != null ? m.get("page") : m.get("index"))
          : Strings.toInt(o);
      if (page != null) out.add(page);
    }
    return out;
  }

  public static Map<String, Object> toMap(UserProgress p) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", p.id);
    m.put("userId", p.userId);
    m.put("bookId", p.bookId);
    m.put("currentPage", p.currentPage);
    m.put("currentCfi", p.currentCfi);
    m.put("percentComplete", p.percentComplete);
    m.put("currentChapter", p.currentChapter);
    m.put("bookmarks", p.bookmarks);
    m.put("highlights", p.highlights);
    m.put("isSaved", p.isSaved);
    m.put("isDownloaded", p.isDownloaded);
    m.put("readingLanguage", p.readingLanguage);
    m.put("totalReadingMinutes", p.totalReadingMinutes);
    m.put("isCompleted", p.isCompleted);
    m.put("lastReadAt", p.lastReadAt);
    m.put("lastDevice", p.lastDevice);
    m.put("createdAt", p.createdAt);
    m.put("updatedAt", p.updatedAt);
    return m;
  }
}

@RestController
class StreakController {
  private final StreakService streaks;

  StreakController(StreakService streaks) {
    this.streaks = streaks;
  }

  @GetMapping("/api/streaks")
  Map<String, Object> get(@AuthenticationPrincipal User user) {
    return streaks.get(user.id);
  }
}
