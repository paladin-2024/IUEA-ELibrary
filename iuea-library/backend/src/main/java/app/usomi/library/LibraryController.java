package app.usomi.library;

import app.usomi.book.Book;
import app.usomi.book.BookService;
import app.usomi.common.ApiException;
import app.usomi.common.Strings;
import app.usomi.progress.UserProgress;
import app.usomi.progress.UserProgressRepository;
import app.usomi.user.User;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** Port of library.controller.js: saved shelf, highlights, collections and downloads. */
@RestController
@RequestMapping("/api/library")
public class LibraryController {
  private final UserProgressRepository progress;
  private final CollectionRepository collections;
  private final BookService books;

  public LibraryController(UserProgressRepository progress, CollectionRepository collections, BookService books) {
    this.progress = progress;
    this.collections = collections;
    this.books = books;
  }

  @GetMapping("/saved")
  @Transactional(readOnly = true)
  public Map<String, Object> saved(@AuthenticationPrincipal User user) {
    return Map.of("books", shelf(progress.findByUserIdAndIsSavedTrueOrderByUpdatedAtDesc(user.id), "savedAt",
        "id", "title", "author", "coverUrl", "category", "fileFormat", "fileUrl"));
  }

  @PostMapping("/save/{bookId}")
  @Transactional
  public Map<String, Object> save(@AuthenticationPrincipal User user, @PathVariable String bookId) {
    UserProgress p = upsert(user.id, bookId);
    p.isSaved = true;
    progress.save(p);
    return Map.of("message", "Book saved.");
  }

  @DeleteMapping("/save/{bookId}")
  @Transactional
  public Map<String, Object> unsave(@AuthenticationPrincipal User user, @PathVariable String bookId) {
    UserProgress p = existing(user.id, bookId);
    p.isSaved = false;
    progress.save(p);
    return Map.of("message", "Book removed from library.");
  }

  @GetMapping("/highlights")
  @Transactional(readOnly = true)
  public Map<String, Object> highlights(@AuthenticationPrincipal User user) {
    List<UserProgress> rows = progress.findByUserId(user.id);
    Map<String, Book> byId = books.byId(rows.stream().map(r -> r.bookId).toList());
    List<Map<String, Object>> out = new ArrayList<>();
    for (UserProgress p : rows) {
      if (p.highlights == null) continue;
      Book b = byId.get(p.bookId);
      for (Map<String, Object> h : p.highlights) {
        Map<String, Object> m = new LinkedHashMap<>(h);
        m.put("bookId", p.bookId);
        m.put("book", b == null ? null : b.pick("id", "title", "author", "coverUrl"));
        out.add(m);
      }
    }
    out.sort((a, b) -> String.valueOf(b.get("createdAt")).compareTo(String.valueOf(a.get("createdAt"))));
    return Map.of("highlights", out);
  }

  @DeleteMapping("/highlights/{bookId}/{highlightId}")
  @Transactional
  public Map<String, Object> deleteHighlight(@AuthenticationPrincipal User user, @PathVariable String bookId,
      @PathVariable String highlightId) {
    UserProgress p = progress.findByUserIdAndBookId(user.id, bookId)
        .orElseThrow(() -> ApiException.notFound("Progress not found."));
    // Express only matched Mongo-era "_id"; also match "id" so highlights created since the Postgres move can be deleted.
    p.highlights = new ArrayList<>(p.highlights.stream()
        .filter(h -> !highlightId.equals(Strings.str(h.get("_id"))) && !highlightId.equals(Strings.str(h.get("id"))))
        .toList());
    progress.save(p);
    return Map.of("message", "Highlight deleted.");
  }

  @GetMapping("/collections")
  public Map<String, Object> collections(@AuthenticationPrincipal User user) {
    return Map.of("collections", collections.findByUserIdOrderByUpdatedAtDesc(user.id));
  }

  @PostMapping("/collections")
  @Transactional
  public ResponseEntity<Map<String, Object>> createCollection(@AuthenticationPrincipal User user,
      @RequestBody Map<String, Object> body) {
    String name = Strings.str(body.get("name"));
    if (Strings.blank(name)) throw ApiException.badRequest("Name is required.");
    Collection c = new Collection();
    c.userId = user.id;
    c.name = name.trim();
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("collection", collections.save(c)));
  }

  @PostMapping("/collections/{id}/books")
  @Transactional
  public Map<String, Object> addToCollection(@AuthenticationPrincipal User user, @PathVariable String id,
      @RequestBody Map<String, Object> body) {
    String bookId = Strings.str(body.get("bookId"));
    if (Strings.blank(bookId)) throw ApiException.badRequest("bookId is required.");
    Collection c = collections.findByIdAndUserId(id, user.id)
        .orElseThrow(() -> ApiException.notFound("Collection not found."));
    if (!c.bookIds.contains(bookId)) {
      c.bookIds = new ArrayList<>(c.bookIds);
      c.bookIds.add(bookId);
      collections.save(c);
    }
    return Map.of("message", "Book added to collection.");
  }

  @DeleteMapping("/collections/{id}")
  @Transactional
  public Map<String, Object> deleteCollection(@AuthenticationPrincipal User user, @PathVariable String id) {
    Collection c = collections.findByIdAndUserId(id, user.id)
        .orElseThrow(() -> ApiException.notFound("Collection not found."));
    collections.delete(c);
    return Map.of("message", "Collection deleted.");
  }

  @GetMapping("/downloads")
  @Transactional(readOnly = true)
  public Map<String, Object> downloads(@AuthenticationPrincipal User user) {
    return Map.of("downloads", shelf(progress.findByUserIdAndIsDownloadedTrueOrderByUpdatedAtDesc(user.id), "downloadedAt",
        "id", "title", "author", "coverUrl", "fileFormat", "fileUrl", "pageCount"));
  }

  @PostMapping("/downloads/{bookId}")
  @Transactional
  public Map<String, Object> markDownloaded(@AuthenticationPrincipal User user, @PathVariable String bookId) {
    UserProgress p = upsert(user.id, bookId);
    p.isDownloaded = true;
    progress.save(p);
    return Map.of("message", "Book marked as downloaded.");
  }

  @DeleteMapping("/downloads/{bookId}")
  @Transactional
  public Map<String, Object> removeDownload(@AuthenticationPrincipal User user, @PathVariable String bookId) {
    UserProgress p = existing(user.id, bookId);
    p.isDownloaded = false;
    progress.save(p);
    return Map.of("message", "Download removed.");
  }

  private List<Map<String, Object>> shelf(List<UserProgress> rows, String atField, String... fields) {
    Map<String, Book> byId = books.byId(rows.stream().map(r -> r.bookId).toList());
    List<Map<String, Object>> out = new ArrayList<>();
    for (UserProgress p : rows) {
      Book b = byId.get(p.bookId);
      if (b == null) continue;
      Map<String, Object> m = b.pick(fields);
      m.put(atField, p.updatedAt);
      m.put("percentComplete", p.percentComplete);
      out.add(m);
    }
    return out;
  }

  private UserProgress upsert(String userId, String bookId) {
    // Accept the external ids ("g123", archive ids) the app may hold for books it resolved.
    String realId = books.findAnyId(bookId).map(b -> b.id)
        .orElseThrow(() -> ApiException.notFound("Book not found."));
    return progress.findByUserIdAndBookId(userId, realId).orElseGet(() -> {
      UserProgress np = new UserProgress();
      np.userId = userId;
      np.bookId = realId;
      return np;
    });
  }

  private UserProgress existing(String userId, String bookId) {
    String realId = books.findAnyId(bookId).map(b -> b.id).orElse(bookId);
    return progress.findByUserIdAndBookId(userId, realId)
        .orElseThrow(() -> ApiException.notFound("Book not in your library."));
  }
}
