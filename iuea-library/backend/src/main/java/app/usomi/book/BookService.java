package app.usomi.book;

import app.usomi.common.ApiException;
import app.usomi.common.Pages;
import app.usomi.common.Strings;
import app.usomi.config.Caches;
import app.usomi.external.CatalogClient;
import app.usomi.progress.UserProgress;
import app.usomi.progress.UserProgressRepository;
import app.usomi.storage.StorageService;
import jakarta.persistence.EntityManager;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class BookService {
  private final BookRepository books;
  private final UserProgressRepository progress;
  private final CatalogClient catalog;
  private final StorageService storage;
  private final EntityManager em;

  public BookService(BookRepository books, UserProgressRepository progress, CatalogClient catalog,
      StorageService storage, EntityManager em) {
    this.books = books;
    this.progress = progress;
    this.catalog = catalog;
    this.storage = storage;
    this.em = em;
  }

  @Transactional(readOnly = true)
  public Map<String, Object> list(String category, String language, String faculty, String sort, Pages p) {
    BookQuery q = new BookQuery().activeOnly()
        .eq("category", "category", category).has("languages", "language", language).has("faculty", "faculty", faculty);
    List<Book> rows = q.list(em, sortOrder(sort), p.offset(), p.limit());
    long total = q.count(em);
    return pageBody("books", rows, total, p);
  }

  /** Top-rated, then newest, then a Gutenberg top-up when the shelf is thin. Cached for 5 minutes. */
  @Cacheable(Caches.FEATURED)
  @Transactional(readOnly = true)
  public Map<String, Object> featured() {
    List<Object> out = new ArrayList<>(new BookQuery().activeOnly().raw("rating > 0").list(em, "rating desc", 0, 10));
    if (out.size() < 10) {
      Set<String> ids = new HashSet<>();
      out.forEach(b -> ids.add(((Book) b).id));
      for (Book b : new BookQuery().activeOnly().list(em, "\"createdAt\" desc", 0, 20)) {
        if (out.size() >= 10) break;
        if (ids.add(b.id)) out.add(b);
      }
    }
    if (out.size() < 10) {
      Set<String> titles = new HashSet<>();
      out.forEach(b -> titles.add(((Book) b).title.toLowerCase()));
      try {
        for (Map<String, Object> ext : catalog.classics()) {
          if (out.size() >= 10) break;
          Object title = ext.get("title");
          if (ext.get("coverUrl") != null && title != null && titles.add(title.toString().toLowerCase())) out.add(ext);
        }
      } catch (RuntimeException ignored) {
        // Featured still works with whatever the DB has.
      }
    }
    return Map.of("books", out);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> continueReading(String userId) {
    List<UserProgress> rows = progress.findInProgress(userId, PageRequest.of(0, 10));
    Map<String, Book> byId = byId(rows.stream().map(r -> r.bookId).toList());
    List<Map<String, Object>> out = new ArrayList<>();
    for (UserProgress p : rows) {
      Book b = byId.get(p.bookId);
      if (b == null) continue;
      Map<String, Object> m = b.toMap();
      Map<String, Object> prog = new LinkedHashMap<>();
      prog.put("percentComplete", p.percentComplete);
      prog.put("currentCfi", p.currentCfi);
      prog.put("lastDevice", p.lastDevice);
      m.put("progress", prog);
      out.add(m);
    }
    return Map.of("books", out);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> search(String q, String category, String language, String faculty, Pages p) {
    if (Strings.blank(q)) throw ApiException.badRequest("Query parameter q is required.");
    BookQuery query = new BookQuery().activeOnly()
        .anyContains("q", q.trim(), "title", "author", "description", "isbn")
        .eq("category", "category", category).has("languages", "language", language).has("faculty", "faculty", faculty);
    List<Book> rows = query.list(em, "\"createdAt\" desc", p.offset(), p.limit());
    long total = query.count(em);

    Set<String> dbTitles = new HashSet<>();
    rows.forEach(b -> dbTitles.add(b.title.toLowerCase()));
    List<Map<String, Object>> external = new ArrayList<>();
    for (Map<String, Object> ext : catalog.searchAll(q.trim())) {
      Object title = ext.get("title");
      if (title != null && dbTitles.contains(title.toString().toLowerCase())) continue;
      if (!Strings.blank(category) && !category.equals(ext.get("category"))) continue;
      if (!Strings.blank(language) && !Strings.toList(ext.get("languages")).contains(language)) continue;
      external.add(ext);
    }
    Map<String, Object> body = pageBody("books", rows, total, p);
    body.put("external", external);
    return body;
  }

  /** Looks up by id, then "g<gutenbergId>" or "se_<Standard Ebooks name>", then archiveId (external ids the mobile app may hold). */
  public Optional<Book> findAnyId(String id) {
    Optional<Book> book = books.findById(id);
    if (book.isEmpty() && id.length() > 1 && id.startsWith("g") && id.substring(1).chars().allMatch(Character::isDigit)) {
      book = books.findByGutenbergId(Integer.parseInt(id.substring(1)));
    }
    if (book.isEmpty() && id.startsWith("se_")) {
      book = Optional.ofNullable(catalog.standardBook(id)).flatMap(b -> books.findFirstByFileUrl(b.get("fileUrl").toString()));
    }
    if (book.isEmpty()) book = books.findFirstByArchiveId(id);
    return book;
  }

  /** A catalogue book that nobody has opened yet (from search or Home) is added on first open. */
  @Transactional
  public Map<String, Object> getById(String id) {
    Optional<Book> book = findAnyId(id);
    if (book.isPresent()) return Map.of("book", withReadableUrl(book.get()));
    Map<String, Object> found = id.matches("g\\d{1,9}") ? catalog.gutenbergBook(Integer.parseInt(id.substring(1)))
        : id.startsWith("se_") ? catalog.standardBook(id) : null;
    if (found == null) throw ApiException.notFound("Book not found.");
    return resolve(found);
  }

  @Transactional(readOnly = true)
  public Map<String, Object> similar(String id) {
    Book book = findAnyId(id).orElseThrow(() -> ApiException.notFound("Book not found."));
    return Map.of("books", books.findSimilar(book.id, book.category, book.author));
  }

  /** Imports an external book into the DB (or returns the existing record). */
  @Transactional
  public Map<String, Object> resolve(Map<String, Object> request) {
    Integer gutenbergId = Strings.toInt(request.get("gutenbergId"));
    // Our catalogue's details win over whatever the app sent.
    Map<String, Object> known = gutenbergId != null ? catalog.gutenbergBook(gutenbergId)
        : catalog.standardBookByFile(Strings.str(request.get("fileUrl")));
    Map<String, Object> body = known == null ? request : known;
    String title = Strings.str(body.get("title"));
    if (Strings.blank(title)) throw ApiException.badRequest("title is required");
    String author = Strings.str(body.get("author"));
    String archiveId = Strings.str(body.get("archiveId"));
    String isbn = Strings.str(body.get("isbn"));

    Optional<Book> existing = Optional.empty();
    if (gutenbergId != null) existing = books.findByGutenbergId(gutenbergId);
    if (existing.isEmpty() && !Strings.blank(archiveId)) existing = books.findFirstByArchiveId(archiveId);
    if (existing.isEmpty() && !Strings.blank(isbn)) existing = books.findFirstByIsbn(isbn);
    if (existing.isEmpty()) {
      String firstAuthor = author == null ? "" : author.split(",")[0].trim();
      existing = books.findByTitleAndAuthorLike(title, BookQuery.escapeLike(firstAuthor));
    }
    if (existing.isPresent()) return Map.of("book", withReadableUrl(existing.get()));

    // Never the link the app sends: any signed-in reader could point a shared book at any file.
    String fileUrl = known == null ? null : Strings.str(known.get("fileUrl"));
    String format = Strings.str(body.get("fileFormat"));
    if (!Strings.blank(archiveId)) {
      try {
        fileUrl = catalog.archiveBookUrl(archiveId);
        if (fileUrl != null) format = fileUrl.toLowerCase().endsWith(".epub") ? "epub" : "pdf";
      } catch (RuntimeException ignored) {
        // Saved without a file; it can be resolved later.
      }
    }

    Book book = gutenbergId != null ? books.findByGutenbergId(gutenbergId).orElse(null)
        : !Strings.blank(archiveId) ? books.findFirstByArchiveId(archiveId).orElse(null) : null;
    if (book == null) {
      book = new Book();
      book.title = title;
      book.author = Strings.orDefault(author, "Unknown");
      book.category = Strings.orDefault(Strings.str(body.get("category")), "General");
      book.isbn = isbn;
      book.fileFormat = format;
      List<String> langs = Strings.toList(body.get("languages"));
      book.languages = langs.isEmpty() ? new ArrayList<>(List.of("English")) : new ArrayList<>(langs);
      book.gutenbergId = gutenbergId;
      book.archiveId = Strings.blank(archiveId) ? null : archiveId;
    }
    book.fileUrl = fileUrl;
    book.coverUrl = Strings.str(body.get("coverUrl"));
    book.description = Strings.str(body.get("description"));
    book.isActive = true;
    return Map.of("book", books.save(book));
  }

  /** Signed R2 URL for uploaded files, or the Archive download for archive-backed books. */
  public Map<String, Object> withReadableUrl(Book book) {
    Map<String, Object> m = book.toMap();
    if (book.fileKey != null) {
      try {
        m.put("fileUrl", storage.signedUrl(book.fileKey));
      } catch (RuntimeException ignored) {
        // keep stored fileUrl
      }
    }
    if (m.get("fileUrl") == null && book.archiveId != null) {
      try {
        m.put("fileUrl", catalog.archiveBookUrl(book.archiveId));
      } catch (RuntimeException ignored) {
        // leave null
      }
    }
    return m;
  }

  public Map<String, Book> byId(List<String> ids) {
    Map<String, Book> out = new LinkedHashMap<>();
    books.findAllById(ids).forEach(b -> out.put(b.id, b));
    return out;
  }

  static Map<String, Object> pageBody(String key, List<?> rows, long total, Pages p) {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put(key, rows);
    body.put("total", total);
    body.put("page", p.page());
    body.put("pages", p.pages(total));
    return body;
  }

  private static String sortOrder(String sort) {
    if ("popular".equals(sort)) return "\"ratingCount\" desc, rating desc";
    if ("rating".equals(sort)) return "rating desc";
    return "\"createdAt\" desc";
  }
}
