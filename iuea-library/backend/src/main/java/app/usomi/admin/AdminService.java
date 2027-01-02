package app.usomi.admin;

import app.usomi.book.Book;
import app.usomi.book.BookRepository;
import app.usomi.chat.ChatSessionRepository;
import app.usomi.borrow.BorrowRequestRepository;
import app.usomi.common.ApiException;
import app.usomi.common.Strings;
import app.usomi.common.Validation;
import app.usomi.library.CollectionRepository;
import app.usomi.notify.PushService;
import app.usomi.progress.UserProgressRepository;
import app.usomi.review.ReviewRepository;
import app.usomi.storage.StorageService;
import app.usomi.user.User;
import app.usomi.user.UserRepository;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

@Service
public class AdminService {
  private static final Set<String> ROLES = Set.of("student", "staff", "admin");

  private final NamedParameterJdbcTemplate jdbc;
  private final UserRepository users;
  private final BookRepository books;
  private final UserProgressRepository progress;
  private final ChatSessionRepository chats;
  private final BorrowRequestRepository loans;
  private final ReviewRepository reviews;
  private final CollectionRepository collections;
  private final StorageService storage;
  private final PushService push;

  public AdminService(NamedParameterJdbcTemplate jdbc, UserRepository users, BookRepository books,
      UserProgressRepository progress, ChatSessionRepository chats, BorrowRequestRepository loans,
      ReviewRepository reviews, CollectionRepository collections, StorageService storage, PushService push) {
    this.jdbc = jdbc;
    this.users = users;
    this.books = books;
    this.progress = progress;
    this.chats = chats;
    this.loans = loans;
    this.reviews = reviews;
    this.collections = collections;
    this.storage = storage;
    this.push = push;
  }

  // ── analytics ────────────────────────────────────────────────────────────────

  public List<Map<String, Object>> sql(String query, Map<String, ?> params) {
    return jdbc.queryForList(query, params);
  }

  public static Instant daysAgo(int days) {
    return Instant.now().minus(days, ChronoUnit.DAYS);
  }

  public static Instant todayStartUtc() {
    return LocalDate.now(ZoneOffset.UTC).atStartOfDay().toInstant(ZoneOffset.UTC);
  }

  public static final String DAILY_READERS = """
      select to_char(date("hour"), 'MM/DD') as date, count(distinct "userId")::integer as count
      from "ReadingLog" where "hour" >= :since
      group by date("hour") order by date("hour")""";

  public static final String DAILY_READS = """
      select to_char(date("hour"), 'MM/DD') as date, count(distinct ("userId", "bookId"))::integer as count
      from "ReadingLog" where "hour" >= :since
      group by date("hour") order by date("hour")""";

  public static final String TOP_BOOKS = """
      select up."bookId", count(*)::integer as sessions,
             coalesce(b.title, 'Unknown') as title, coalesce(b.author, 'Unknown') as author,
             b."coverUrl", b.category, b."gutenbergId"
      from "UserProgress" up left join "Book" b on b.id = up."bookId"
      group by up."bookId", b.id order by sessions desc limit 10""";

  public static final String LANG_DIST = """
      select lang as name, count(*)::integer as value
      from "Book", unnest(languages) as lang where "isActive" = true
      group by lang order by value desc""";

  public static final String HOURLY = """
      select extract(dow from "hour")::integer as day, extract(hour from "hour")::integer as hour,
             count(*)::integer as count
      from "ReadingLog" where "hour" >= :since group by 1, 2""";

  public static final String DAILY_SIGNUPS = """
      select to_char(date("createdAt"), 'MM/DD') as date, count(*)::integer as count
      from "User" where "createdAt" >= :since
      group by date("createdAt") order by date("createdAt")""";

  // ── books ────────────────────────────────────────────────────────────────────

  @Transactional
  public Book uploadBook(Map<String, String> form, MultipartFile bookFile, MultipartFile coverFile) {
    Validation v = new Validation();
    String title = trim(form.get("title"));
    String author = trim(form.get("author"));
    if (Strings.blank(title)) v.add("title", "title is required.");
    if (Strings.blank(author)) v.add("author", "author is required.");
    Integer year = null;
    if (!Strings.blank(form.get("publishedYear"))) {
      year = Strings.toInt(form.get("publishedYear"));
      if (year == null || year < 1000 || year > 2100) v.add("publishedYear", "publishedYear must be between 1000 and 2100.");
    }
    if (coverFile != null && !coverFile.isEmpty()
        && (coverFile.getContentType() == null || !coverFile.getContentType().startsWith("image/"))) {
      v.add("coverFile", "Cover must be an image.");
    }
    v.throwIfAny();

    Book book = new Book();
    book.title = title;
    book.author = author;
    book.description = Strings.orDefault(trim(form.get("description")), "");
    book.category = Strings.orDefault(trim(form.get("category")), "General");
    book.faculty = new ArrayList<>(Strings.toList(form.get("faculty")));
    book.tags = new ArrayList<>(Strings.toList(form.get("tags")));
    List<String> langs = Strings.toList(form.get("languages"));
    book.languages = new ArrayList<>(langs.isEmpty() ? List.of("English") : langs);
    book.publishedYear = year;
    book = books.saveAndFlush(book);

    if (bookFile != null && !bookFile.isEmpty()) {
      String ext = StorageService.ext(bookFile.getOriginalFilename(), "epub");
      book.fileUrl = storage.uploadBookFile(bookFile, book.id);
      book.fileKey = "books/" + book.id + "." + ext;
      book.fileFormat = ext;
    }
    if (coverFile != null && !coverFile.isEmpty()) {
      try {
        book.coverUrl = storage.uploadCover(coverFile.getBytes(), book.id);
      } catch (IOException e) {
        throw new UncheckedIOException(e);
      }
    }
    book = books.save(book);
    push.notifyNewBook(book);
    return book;
  }

  /** Only the fields actually sent are changed (Express reset faculty/tags/languages to [] on every PATCH). */
  @Transactional
  public Book updateBook(String id, Map<String, Object> body) {
    Book book = books.findById(id).orElseThrow(() -> ApiException.notFound("Book not found."));
    Validation v = new Validation();
    boolean any = false;
    for (var e : body.entrySet()) {
      Object val = e.getValue();
      switch (e.getKey()) {
        case "title", "author" -> {
          if (!(val instanceof String s) || s.isBlank()) v.add(e.getKey(), e.getKey() + " is required.");
          else if (e.getKey().equals("title")) book.title = s.trim();
          else book.author = s.trim();
        }
        case "description" -> book.description = val == null ? null : val.toString().trim();
        case "category" -> book.category = val == null ? book.category : val.toString().trim();
        case "isbn" -> book.isbn = Strings.str(val);
        case "fileFormat" -> book.fileFormat = Strings.str(val);
        case "isActive" -> {
          if (!(val instanceof Boolean b)) v.add("isActive", "Expected boolean.");
          else book.isActive = b;
        }
        case "faculty" -> book.faculty = new ArrayList<>(Strings.toList(val));
        case "tags" -> book.tags = new ArrayList<>(Strings.toList(val));
        case "languages" -> book.languages = new ArrayList<>(Strings.toList(val));
        case "publishedYear" -> {
          Integer y = Strings.toInt(val);
          if (val != null && (y == null || y < 1000 || y > 2100)) v.add("publishedYear", "publishedYear must be between 1000 and 2100.");
          else book.publishedYear = y;
        }
        case "pageCount" -> {
          Integer n = Strings.toInt(val);
          if (val != null && (n == null || n < 0)) v.add("pageCount", "pageCount must be >= 0.");
          else book.pageCount = n;
        }
        case "rating" -> {
          Double r = Strings.toDouble(val);
          if (r == null || r < 0 || r > 5) v.add("rating", "rating must be between 0 and 5.");
          else book.rating = r;
        }
        case "ratingCount" -> {
          Integer n = Strings.toInt(val);
          if (n == null || n < 0) v.add("ratingCount", "ratingCount must be >= 0.");
          else book.ratingCount = n;
        }
        case "coverUrl", "fileUrl" -> {
          if (val != null && !Validation.isUrl(val)) v.add(e.getKey(), "Invalid url");
          else if (e.getKey().equals("coverUrl")) book.coverUrl = (String) val;
          else book.fileUrl = (String) val;
        }
        default -> {
          continue;
        }
      }
      any = true;
    }
    v.throwIfAny();
    if (!any) throw ApiException.badRequest("No updatable fields provided.");
    return books.save(book);
  }

  @Transactional
  public Book importBook(Map<String, Object> body) {
    String title = Strings.str(body.get("title"));
    String author = Strings.str(body.get("author"));
    if (Strings.blank(title) || Strings.blank(author)) throw ApiException.badRequest("title and author are required.");
    Integer gutenbergId = Strings.toInt(body.get("gutenbergId"));
    String archiveId = Strings.str(body.get("archiveId"));
    Book book = gutenbergId != null ? books.findByGutenbergId(gutenbergId).orElseGet(Book::new)
        : !Strings.blank(archiveId) ? books.findFirstByArchiveId(archiveId).orElseGet(Book::new)
        : new Book();
    book.title = title;
    book.author = author;
    book.description = Strings.orDefault(Strings.str(body.get("description")), "");
    book.coverUrl = blankToNull(Strings.str(body.get("coverUrl")));
    book.fileUrl = blankToNull(Strings.str(body.get("fileUrl")));
    book.fileFormat = blankToNull(Strings.str(body.get("fileFormat")));
    book.category = Strings.orDefault(Strings.str(body.get("category")), "General");
    book.faculty = new ArrayList<>(Strings.toList(body.get("faculty")));
    List<String> langs = Strings.toList(body.get("languages"));
    book.languages = new ArrayList<>(langs.isEmpty() ? List.of("English") : langs);
    book.publishedYear = Strings.toInt(body.get("publishedYear"));
    book.pageCount = Strings.toInt(body.get("pageCount"));
    Double rating = Strings.toDouble(body.get("rating"));
    book.rating = rating == null ? 0 : rating;
    Integer rc = Strings.toInt(body.get("ratingCount"));
    book.ratingCount = rc == null ? 0 : rc;
    book.isActive = true;
    if (gutenbergId != null) book.gutenbergId = gutenbergId;
    if (!Strings.blank(archiveId)) book.archiveId = archiveId;
    book = books.save(book);
    push.notifyNewBook(book);
    return book;
  }

  // ── users ────────────────────────────────────────────────────────────────────

  @Transactional
  public void deleteUser(String id, User actingAdmin) {
    if (id.equals(actingAdmin.id)) throw ApiException.badRequest("You cannot delete your own account.");
    if (!users.existsById(id)) throw ApiException.notFound("User not found.");
    progress.deleteByUserId(id);
    chats.deleteByUserId(id);
    loans.deleteByUserId(id);
    reviews.deleteByUserId(id);
    collections.deleteByUserId(id);
    users.deleteById(id);
  }

  @Transactional
  public Map<String, Object> setRole(String id, String role) {
    if (!ROLES.contains(role)) {
      throw Validation.failed(Map.of("role", List.of("Invalid role. Must be student, staff, or admin.")));
    }
    User u = users.findById(id).orElseThrow(() -> ApiException.notFound("User not found."));
    u.role = role;
    users.save(u);
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("id", u.id);
    out.put("name", u.name);
    out.put("email", u.email);
    out.put("role", u.role);
    return out;
  }

  public int broadcast(String title, String body, String targetRole, Map<String, Object> data) {
    if (!push.enabled()) {
      throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Notifications are not set up on the server yet.");
    }
    List<User> targets = targetRole == null ? users.findByIsActiveTrue() : users.findByRoleAndIsActiveTrue(targetRole);
    Set<String> tokens = new LinkedHashSet<>();
    for (User u : targets) {
      if (!PushService.wants(u, "announcements")) continue;
      for (String t : new String[] {u.fcmToken, u.fcmTokenMobile, u.fcmTokenWeb}) if (t != null) tokens.add(t);
    }
    return push.sendMulticast(new ArrayList<>(tokens), title, body, data);
  }

  private static String trim(String s) {
    return s == null ? null : s.trim();
  }

  private static String blankToNull(String s) {
    return Strings.blank(s) ? null : s;
  }
}
