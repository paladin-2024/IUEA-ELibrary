package app.usomi.external;

import app.usomi.config.Caches;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.util.UriUtils;
import tools.jackson.databind.JsonNode;

/** Free books from Project Gutenberg, Standard Ebooks and Internet Archive's library scans, shaped like our Book model. */
@Component
public class CatalogClient {
  private static final Logger log = LoggerFactory.getLogger(CatalogClient.class);
  /** Gutenberg results never wait longer than this for Archive. */
  private static final long ARCHIVE_BUDGET_MS = 2000;

  private final RestClient http;
  private final GutenbergCatalog gutenberg;
  private final StandardCatalog standard;
  private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

  public CatalogClient(RestClient http, GutenbergCatalog gutenberg, StandardCatalog standard) {
    this.http = http;
    this.gutenberg = gutenberg;
    this.standard = standard;
  }

  /** Every result opens in the app: Gutenberg from our own catalogue first, then Archive. Cached per query. */
  @Cacheable(cacheNames = Caches.EXTERNAL_SEARCH, key = "#query.toLowerCase()", unless = "#result.isEmpty()")
  public List<Map<String, Object>> searchAll(String query) {
    var archive = CompletableFuture.supplyAsync(() -> safe(() -> searchArchive(query)), pool)
        .completeOnTimeout(List.of(), ARCHIVE_BUDGET_MS, TimeUnit.MILLISECONDS);
    List<Map<String, Object>> merged = new ArrayList<>(searchGutenberg(query));
    merged.addAll(standard.searchOthers(query, 10));
    merged.addAll(archive.join());
    return dedupByTitleAndAuthor(merged);
  }

  public List<Map<String, Object>> searchGutenberg(String query) {
    return gutenberg.search(query, 40);
  }

  public List<Map<String, Object>> classics() {
    return gutenberg.classics(20);
  }

  public int gutenbergSize() {
    return gutenberg.size();
  }

  public int standardSize() {
    return standard.size();
  }

  public Map<String, Object> gutenbergBook(int id) {
    return gutenberg.byId(id);
  }

  public Map<String, Object> standardBook(String id) {
    return standard.byId(id);
  }

  public Map<String, Object> standardBookByFile(String fileUrl) {
    return standard.byFile(fileUrl);
  }

  /**
   * Only scans made by libraries, with an EPUB and open to everyone. Archive's community uploads are
   * left out because many are pirated copies of books still in copyright.
   */
  public List<Map<String, Object>> searchArchive(String query) {
    String words = query.replaceAll("[^\\p{L}\\p{N}]+", " ").trim();
    if (words.isEmpty()) return List.of();
    String q = "(title:(" + words + ") OR creator:(" + words + ")) AND mediatype:texts AND format:EPUB"
        + " AND -access-restricted-item:true AND collection:(americana OR toronto OR cdl OR europeanlibraries)"
        + " AND -collection:(opensource OR inlibrary OR printdisabled)";
    JsonNode data = http.get().uri(u -> u.scheme("https").host("archive.org").path("/advancedsearch.php")
            .queryParam("q", "{q}").queryParam("fl[]", "identifier", "title", "creator", "language")
            .queryParam("sort[]", "downloads desc").queryParam("rows", 20).queryParam("output", "json").build(q))
        .retrieve().body(JsonNode.class);
    List<Map<String, Object>> out = new ArrayList<>();
    for (JsonNode d : data.path("response").path("docs")) {
      String id = d.path("identifier").asString();
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", id);
      m.put("source", "archive");
      m.put("archiveId", id);
      m.put("title", first(d.path("title"), "Unknown Title"));
      m.put("author", personName(first(d.path("creator"), "")));
      m.put("category", "General");
      m.put("languages", List.of(languageName(first(d.path("language"), "eng"))));
      m.put("coverUrl", "https://archive.org/services/img/" + id);
      m.put("fileFormat", "epub");
      m.put("isExternal", true);
      out.add(m);
    }
    return out;
  }

  /**
   * Readable file for an Archive item: EPUB first, else a text-layer PDF. Plain "PDF" on Archive.org
   * is usually a scanned image, which the reader can't use.
   */
  @Cacheable(cacheNames = Caches.ARCHIVE_FILE, key = "#identifier", unless = "#result == null")
  public String archiveBookUrl(String identifier) {
    JsonNode data = http.get().uri("https://archive.org/metadata/{id}", identifier).retrieve().body(JsonNode.class);
    if ("true".equals(data.path("metadata").path("access-restricted-item").asString(""))) return null;
    String epub = null, textPdf = null, anyPdf = null;
    for (JsonNode f : data.path("files")) {
      String name = f.path("name").asString("");
      String format = f.path("format").asString("");
      String lower = name.toLowerCase();
      if (epub == null && lower.endsWith(".epub") && !lower.endsWith("_lcp.epub")) epub = name;
      if (textPdf == null && ("Text PDF".equals(format) || "Additional Text PDF".equals(format))) textPdf = name;
      if (anyPdf == null && lower.endsWith(".pdf")) anyPdf = name;
    }
    String file = epub != null ? epub : textPdf != null ? textPdf : anyPdf;
    return file == null ? null : "https://archive.org/download/" + identifier + "/" + UriUtils.encodePath(file, StandardCharsets.UTF_8);
  }

  private static String first(JsonNode n, String fallback) {
    if (n == null || n.isMissingNode() || n.isNull()) return fallback;
    if (n.isArray()) return n.isEmpty() ? fallback : n.get(0).asString(fallback);
    return n.asString(fallback);
  }

  /** "Doyle, Arthur Conan, Sir, 1859-1930" becomes "Arthur Conan Doyle". */
  static String personName(String raw) {
    String name = raw.replaceAll("\\s*[\\[(].*?[\\])]", "").replaceAll(",?\\s*(active |approximately )?-?\\d.*$", "").trim();
    String[] parts = name.split(",\\s*");
    if (name.isEmpty()) return "Unknown";
    return parts.length < 2 ? name : parts[1] + " " + parts[0];
  }

  /** "en" and "eng" become "English"; names pass through. */
  static String languageName(String code) {
    return code.length() > 3 ? code : Locale.of(code).getDisplayLanguage(Locale.ENGLISH);
  }

  /** The same work often has several editions; keep the best-ranked one. */
  static List<Map<String, Object>> dedupByTitleAndAuthor(List<Map<String, Object>> items) {
    Map<String, Map<String, Object>> seen = new LinkedHashMap<>();
    for (Map<String, Object> item : items) {
      String title = item.get("title").toString().split("\\s*[:;(/]")[0].replaceFirst("(?i)^(the|a|an) ", "");
      String author = item.get("author").toString();
      seen.putIfAbsent((title + "|" + author.substring(author.lastIndexOf(' ') + 1)).toLowerCase(), item);
    }
    return new ArrayList<>(seen.values());
  }

  private static List<Map<String, Object>> safe(java.util.function.Supplier<List<Map<String, Object>>> call) {
    try {
      return call.get();
    } catch (RuntimeException e) {
      log.debug("External catalog call failed: {}", e.getMessage());
      return List.of();
    }
  }
}
