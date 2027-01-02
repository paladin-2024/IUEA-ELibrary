package app.usomi.admin;

import app.usomi.book.Book;
import app.usomi.book.BookRepository;
import app.usomi.chat.ChatSessionRepository;
import app.usomi.common.ApiException;
import app.usomi.common.Pages;
import app.usomi.common.Strings;
import app.usomi.common.Validation;
import app.usomi.config.AppProperties;
import app.usomi.external.CatalogClient;
import app.usomi.notify.PushService;
import app.usomi.podcast.Podcast;
import app.usomi.podcast.PodcastRepository;
import app.usomi.podcast.PodcastService;
import app.usomi.progress.UserProgress;
import app.usomi.progress.UserProgressRepository;
import app.usomi.user.User;
import app.usomi.user.UserRepository;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

/** /api/admin/** (role check in SecurityConfig). */
@RestController
@RequestMapping("/api/admin")
public class AdminController {
  private final AdminService admin;
  private final UserRepository users;
  private final BookRepository books;
  private final UserProgressRepository progress;
  private final ChatSessionRepository chats;
  private final PodcastRepository podcasts;
  private final PodcastService podcastService;
  private final CatalogClient catalog;
  private final EntityManager em;
  private final AppProperties props;
  private final PushService push;

  public AdminController(AdminService admin, UserRepository users, BookRepository books, UserProgressRepository progress,
      ChatSessionRepository chats, PodcastRepository podcasts, PodcastService podcastService, CatalogClient catalog,
      EntityManager em, AppProperties props, PushService push) {
    this.admin = admin;
    this.users = users;
    this.books = books;
    this.progress = progress;
    this.chats = chats;
    this.podcasts = podcasts;
    this.podcastService = podcastService;
    this.catalog = catalog;
    this.em = em;
    this.props = props;
    this.push = push;
  }

  // ── dashboard & analytics ────────────────────────────────────────────────────

  @GetMapping("/stats")
  @Transactional(readOnly = true)
  public Map<String, Object> stats() {
    Map<String, Object> stats = new LinkedHashMap<>();
    stats.put("users", users.countByIsActiveTrue());
    stats.put("books", books.countByIsActiveTrue());
    stats.put("sessions", chats.count());
    stats.put("downloadsToday", progress.countByIsDownloadedTrueAndUpdatedAtGreaterThanEqual(AdminService.todayStartUtc()));
    stats.put("podcastPlays", podcasts.sumPlays());
    stats.put("completedBooks", progress.countByIsCompletedTrue());
    List<Map<String, Object>> recent = users.findTop10ByOrderByCreatedAtDesc().stream().map(u -> {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", u.id);
      m.put("name", u.name);
      m.put("email", u.email);
      m.put("faculty", u.faculty);
      m.put("role", u.role);
      m.put("createdAt", u.createdAt);
      m.put("isActive", u.isActive);
      return m;
    }).toList();
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("stats", stats);
    body.put("recentUsers", recent);
    body.put("dailyReaders", admin.sql(AdminService.DAILY_READERS, Map.of("since", ts(AdminService.daysAgo(30)))));
    return body;
  }

  @GetMapping("/analytics")
  @Transactional(readOnly = true)
  public Map<String, Object> analytics() {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("dailyReads", admin.sql(AdminService.DAILY_READS, Map.of("since", ts(AdminService.daysAgo(30)))));
    body.put("topBooks", admin.sql(AdminService.TOP_BOOKS, Map.of()));
    body.put("langDist", admin.sql(AdminService.LANG_DIST, Map.of()));
    body.put("hourlyActivity", admin.sql(AdminService.HOURLY, Map.of("since", ts(AdminService.daysAgo(7)))));
    body.put("dailySignups", admin.sql(AdminService.DAILY_SIGNUPS, Map.of("since", ts(AdminService.daysAgo(30)))));
    return body;
  }

  @GetMapping("/analytics/top-books")
  public Map<String, Object> topBooks() {
    return Map.of("topBooks", admin.sql(AdminService.TOP_BOOKS, Map.of()));
  }

  @GetMapping("/analytics/user-growth")
  public Map<String, Object> userGrowth() {
    return Map.of("dailySignups", admin.sql(AdminService.DAILY_SIGNUPS, Map.of("since", ts(AdminService.daysAgo(30)))));
  }

  @PostMapping("/notifications/push")
  public Map<String, Object> push(@RequestBody Map<String, Object> body) {
    Validation v = new Validation();
    String title = Strings.str(body.get("title"));
    String text = Strings.str(body.get("body"));
    String role = Strings.str(body.get("targetRole"));
    if (Strings.blank(title)) v.add("title", "title is required.");
    if (Strings.blank(text)) v.add("body", "body is required.");
    if (role != null && !Set.of("student", "staff", "admin").contains(role)) v.add("targetRole", "Invalid targetRole.");
    v.throwIfAny();
    @SuppressWarnings("unchecked")
    Map<String, Object> data = body.get("data") instanceof Map<?, ?> m ? (Map<String, Object>) m : Map.of();
    int sent = admin.broadcast(title.trim(), text.trim(), role, data);
    return Map.of("message", "Notification sent to " + sent + " device(s).", "sent", sent);
  }

  /** What is really set up on this server, for the Settings page. */
  @GetMapping("/status")
  public Map<String, Object> status() {
    return Map.of(
        "assistant", !Strings.blank(props.geminiApiKey()),
        "notifications", push.enabled(),
        "fileStorage", props.r2().configured(),
        "email", !Strings.blank(props.mailFrom()),
        "googleSignIn", !props.googleAudiences().isEmpty(),
        "standardEbooks", !Strings.blank(props.standardEbooksEmail()),
        "podcastIndex", props.podcastIndex().configured(),
        "standardBooks", catalog.standardSize(),
        "catalogBooks", catalog.gutenbergSize());
  }

  // ── books ────────────────────────────────────────────────────────────────────

  @GetMapping("/books")
  @Transactional(readOnly = true)
  @SuppressWarnings("unchecked")
  public Map<String, Object> books(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String category,
      @RequestParam(defaultValue = "") String source, @RequestParam(required = false) String page,
      @RequestParam(required = false) String limit) {
    Pages p = Pages.of(page, limit, 30, 100);
    List<String> where = new ArrayList<>();
    Map<String, Object> params = new LinkedHashMap<>();
    if (!q.isBlank()) {
      where.add("(title ilike :q or author ilike :q)");
      params.put("q", "%" + q.replace("%", "\\%").replace("_", "\\_") + "%");
    }
    if (!category.isBlank()) {
      where.add("category = :category");
      params.put("category", category);
    }
    switch (source) {
      case "archive" -> where.add("\"archiveId\" is not null");
      case "gutenberg" -> where.add("\"gutenbergId\" is not null");
      case "upload" -> where.add("\"fileUrl\" is not null");
      default -> { }
    }
    String clause = where.isEmpty() ? "" : " where " + String.join(" and ", where);
    var listQ = em.createNativeQuery("select * from \"Book\"" + clause + " order by \"createdAt\" desc offset "
        + p.offset() + " limit " + p.limit(), Book.class);
    var countQ = em.createNativeQuery("select count(*) from \"Book\"" + clause);
    params.forEach((k, v) -> {
      listQ.setParameter(k, v);
      countQ.setParameter(k, v);
    });
    List<Book> rows = listQ.getResultList();
    long total = ((Number) countQ.getSingleResult()).longValue();
    return page("books", rows, total, p);
  }

  @GetMapping("/books/discover")
  @Transactional(readOnly = true)
  public Map<String, Object> discover(@RequestParam(defaultValue = "academic") String q,
      @RequestParam(defaultValue = "gutenberg") String source) {
    List<Map<String, Object>> results = switch (source) {
      case "gutenberg" -> catalog.searchGutenberg(q);
      case "archive" -> catalog.searchArchive(q);
      default -> List.of();
    };
    Set<Object> inDb = new HashSet<>();
    if ("archive".equals(source)) {
      books.findByArchiveIdIn(results.stream().map(b -> Strings.str(b.get("archiveId"))).toList()).forEach(b -> inDb.add(b.archiveId));
    } else {
      books.findByGutenbergIdIn(results.stream().map(b -> Strings.toInt(b.get("gutenbergId"))).toList())
          .forEach(b -> inDb.add(b.gutenbergId));
    }
    List<Map<String, Object>> annotated = new ArrayList<>();
    for (Map<String, Object> b : results) {
      Map<String, Object> m = new LinkedHashMap<>(b);
      m.put("alreadyImported", inDb.contains(b.get("archive".equals(source) ? "archiveId" : "gutenbergId")));
      annotated.add(m);
    }
    return Map.of("books", annotated, "total", annotated.size());
  }

  @PostMapping("/books/import")
  public ResponseEntity<Map<String, Object>> importBook(@RequestBody Map<String, Object> body) {
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("book", admin.importBook(body)));
  }

  @PostMapping(value = "/books", consumes = "multipart/form-data")
  public ResponseEntity<Map<String, Object>> upload(@RequestParam Map<String, String> form,
      @RequestParam(value = "bookFile", required = false) MultipartFile bookFile,
      @RequestParam(value = "coverFile", required = false) MultipartFile coverFile) {
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("book", admin.uploadBook(form, bookFile, coverFile)));
  }

  @PatchMapping("/books/{id}/toggle")
  @Transactional
  public Map<String, Object> toggleBook(@PathVariable String id) {
    Book b = books.findById(id).orElseThrow(() -> ApiException.notFound("Book not found."));
    b.isActive = !b.isActive;
    books.save(b);
    return Map.of("book", b, "message", b.isActive ? "Book activated." : "Book deactivated.");
  }

  @PatchMapping("/books/{id}")
  public Map<String, Object> updateBook(@PathVariable String id, @RequestBody Map<String, Object> body) {
    return Map.of("book", admin.updateBook(id, body));
  }

  @DeleteMapping("/books/{id}")
  @Transactional
  public Map<String, Object> archiveBook(@PathVariable String id) {
    Book b = books.findById(id).orElseThrow(() -> ApiException.notFound("Book not found."));
    b.isActive = false;
    books.save(b);
    return Map.of("message", "Book archived.", "book", b);
  }

  // ── users ────────────────────────────────────────────────────────────────────

  @GetMapping("/users")
  @Transactional(readOnly = true)
  public Map<String, Object> users(@RequestParam(defaultValue = "") String q, @RequestParam(defaultValue = "") String faculty,
      @RequestParam(required = false) String page, @RequestParam(required = false) String limit) {
    Pages p = Pages.of(page, limit, 50, 200);
    List<Map<String, Object>> rows = users.search(q.trim(), faculty, PageRequest.of(p.page() - 1, p.limit())).stream()
        .map(AdminController::userRow).toList();
    return page("users", rows, users.countSearch(q.trim(), faculty), p);
  }

  @GetMapping("/users/{id}")
  @Transactional(readOnly = true)
  public Map<String, Object> user(@PathVariable String id) {
    User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found."));
    Map<String, Object> um = new LinkedHashMap<>();
    um.put("id", u.id);
    um.put("name", u.name);
    um.put("email", u.email);
    um.put("faculty", u.faculty);
    um.put("role", u.role);
    um.put("isActive", u.isActive);
    um.put("createdAt", u.createdAt);
    List<UserProgress> rows = progress.findAllForUser(id, PageRequest.of(0, 20));
    Map<String, Book> byId = new LinkedHashMap<>();
    books.findAllById(rows.stream().map(r -> r.bookId).toList()).forEach(b -> byId.put(b.id, b));
    List<Map<String, Object>> prog = new ArrayList<>();
    for (UserProgress r : rows) {
      Map<String, Object> m = app.usomi.progress.ProgressController.toMap(r);
      Book b = byId.get(r.bookId);
      m.put("book", b == null ? null : b.pick("title", "author", "coverUrl", "fileFormat"));
      prog.add(m);
    }
    return Map.of("user", um, "progress", prog);
  }

  @PatchMapping("/users/{id}/suspend")
  @Transactional
  public Map<String, Object> suspend(@AuthenticationPrincipal User me, @PathVariable String id) {
    if (id.equals(me.id)) throw ApiException.badRequest("You cannot suspend your own account.");
    User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found."));
    u.isActive = !u.isActive;
    users.save(u);
    Map<String, Object> um = new LinkedHashMap<>();
    um.put("id", u.id);
    um.put("name", u.name);
    um.put("email", u.email);
    um.put("isActive", u.isActive);
    return Map.of("user", um, "message", u.isActive ? "User reactivated." : "User suspended.");
  }

  @PatchMapping("/users/{id}/role")
  public Map<String, Object> role(@PathVariable String id, @RequestBody Map<String, Object> body) {
    return Map.of("user", admin.setRole(id, Strings.str(body.get("role"))));
  }

  @DeleteMapping("/users/{id}")
  public Map<String, Object> deleteUser(@AuthenticationPrincipal User me, @PathVariable String id) {
    admin.deleteUser(id, me);
    return Map.of("message", "User deleted.");
  }

  // ── podcasts ─────────────────────────────────────────────────────────────────

  @PostMapping("/sync-podcasts")
  public Map<String, Object> syncPodcasts() {
    podcastService.syncAll();
    return Map.of("message", "Podcast RSS feeds refreshed successfully.");
  }

  @GetMapping("/podcasts")
  @Transactional(readOnly = true)
  public Map<String, Object> podcasts(@RequestParam(defaultValue = "") String q, @RequestParam(required = false) String page,
      @RequestParam(required = false) String limit) {
    Pages p = Pages.of(page, limit, 30, 100);
    return page("podcasts", podcasts.adminSearch(q.trim(), PageRequest.of(p.page() - 1, p.limit())),
        podcasts.adminCount(q.trim()), p);
  }

  @GetMapping("/podcasts/discover")
  public Map<String, Object> discoverPodcasts(@RequestParam String q) {
    return Map.of("podcasts", podcastService.find(q.trim(), "All"));
  }

  @PostMapping("/podcasts")
  public ResponseEntity<Map<String, Object>> addPodcast(@RequestBody Map<String, Object> body) {
    String rss = Strings.str(body.get("rssUrl"));
    if (!Validation.isUrl(rss)) throw Validation.failed(Map.of("rssUrl", List.of("rssUrl must be a valid URL.")));
    Podcast p = podcastService.sync(rss, Strings.orDefault(Strings.str(body.get("category")), "Education"),
        Strings.orDefault(Strings.str(body.get("language")), "English"));
    if (p == null) throw new ApiException(HttpStatus.BAD_GATEWAY, "Could not read that RSS feed.");
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("podcast", p));
  }

  @PatchMapping("/podcasts/{id}")
  @Transactional
  public Map<String, Object> updatePodcast(@PathVariable String id, @RequestBody Map<String, Object> body) {
    Podcast p = podcasts.findById(id).orElseThrow(() -> ApiException.notFound("Podcast not found."));
    boolean any = false;
    for (String f : List.of("title", "description", "category", "language")) {
      String val = Strings.str(body.get(f));
      if (Strings.blank(val)) continue;
      any = true;
      switch (f) {
        case "title" -> p.title = val.trim();
        case "description" -> p.description = val.trim();
        case "category" -> p.category = val.trim();
        default -> p.language = val.trim();
      }
    }
    if (!any) throw Validation.failed(Map.of());
    return Map.of("podcast", podcasts.save(p));
  }

  @DeleteMapping("/podcasts/{id}")
  @Transactional
  public Map<String, Object> archivePodcast(@PathVariable String id) {
    Podcast p = podcasts.findById(id).orElseThrow(() -> ApiException.notFound("Podcast not found."));
    p.isActive = false;
    podcasts.save(p);
    return Map.of("message", "Podcast archived.");
  }

  private static Map<String, Object> userRow(User u) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", u.id);
    m.put("name", u.name);
    m.put("email", u.email);
    m.put("studentId", u.studentId);
    m.put("faculty", u.faculty);
    m.put("role", u.role);
    m.put("avatar", u.avatar);
    m.put("isActive", u.isActive);
    m.put("createdAt", u.createdAt);
    m.put("updatedAt", u.updatedAt);
    m.put("preferredLanguages", u.preferredLanguages);
    m.put("readingGoal", u.readingGoal);
    return m;
  }

  private static Map<String, Object> page(String key, List<?> rows, long total, Pages p) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put(key, rows);
    body.put("total", total);
    body.put("page", p.page());
    body.put("pages", p.pages(total));
    return body;
  }

  private static java.sql.Timestamp ts(java.time.Instant i) {
    return java.sql.Timestamp.from(i);
  }
}
