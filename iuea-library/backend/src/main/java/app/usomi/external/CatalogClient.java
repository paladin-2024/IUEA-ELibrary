package app.usomi.external;

import app.usomi.config.Caches;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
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
import tools.jackson.databind.JsonNode;

/** Internet Archive, Project Gutenberg (Gutendex) and Open Library, shaped like our Book model. */
@Component
public class CatalogClient {
  private static final Logger log = LoggerFactory.getLogger(CatalogClient.class);
  /** Whole external fan-out must finish inside this budget; whatever is late is dropped. */
  private static final long FANOUT_BUDGET_MS = 3500;

  private final RestClient http;
  private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

  public CatalogClient(RestClient http) {
    this.http = http;
  }

  /** Archive + Gutenberg + Open Library in parallel, de-duplicated, cached per query. */
  @Cacheable(cacheNames = Caches.EXTERNAL_SEARCH, key = "#query.toLowerCase()", unless = "#result.isEmpty()")
  public List<Map<String, Object>> searchAll(String query) {
    var archive = CompletableFuture.supplyAsync(() -> safe(() -> searchArchive(query)), pool);
    var gutenberg = CompletableFuture.supplyAsync(() -> safe(() -> searchGutenberg(query)), pool);
    var openLib = CompletableFuture.supplyAsync(() -> safe(() -> searchOpenLibrary(query, 40)), pool);
    try {
      CompletableFuture.allOf(archive, gutenberg, openLib).get(FANOUT_BUDGET_MS, TimeUnit.MILLISECONDS);
    } catch (Exception ignored) {
      // Timed out: use whatever already finished.
    }
    List<Map<String, Object>> merged = new ArrayList<>();
    merged.addAll(archive.getNow(List.of()));
    merged.addAll(gutenberg.getNow(List.of()));
    merged.addAll(openLib.getNow(List.of()));
    return dedupByIsbnOrTitle(merged);
  }

  @Cacheable(cacheNames = Caches.GUTENBERG_FILL, key = "#query")
  public List<Map<String, Object>> gutenbergCached(String query) {
    return searchGutenberg(query);
  }

  public List<Map<String, Object>> searchArchive(String query) {
    JsonNode data = http.get().uri(u -> u.scheme("https").host("archive.org").path("/advancedsearch.php")
            .queryParam("q", query + " AND mediatype:texts")
            .queryParam("fl[]", "identifier", "title", "creator", "subject", "language")
            .queryParam("rows", 20).queryParam("output", "json").build())
        .retrieve().body(JsonNode.class);
    List<Map<String, Object>> out = new ArrayList<>();
    for (JsonNode d : data.path("response").path("docs")) {
      String id = d.path("identifier").asString();
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", id);
      m.put("source", "archive");
      m.put("archiveId", id);
      m.put("title", first(d.path("title"), "Unknown Title"));
      m.put("author", first(d.path("creator"), "Unknown"));
      m.put("category", first(d.path("subject"), "General"));
      m.put("coverUrl", "https://archive.org/services/img/" + id);
      m.put("fileFormat", "external");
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
    String epub = null, textPdf = null, anyPdf = null;
    for (JsonNode f : data.path("files")) {
      String name = f.path("name").asString("");
      String format = f.path("format").asString("");
      String lower = name.toLowerCase();
      if (epub == null && lower.endsWith(".epub")) epub = name;
      if (textPdf == null && ("Text PDF".equals(format) || "Additional Text PDF".equals(format))) textPdf = name;
      if (anyPdf == null && lower.endsWith(".pdf")) anyPdf = name;
    }
    String file = epub != null ? epub : textPdf != null ? textPdf : anyPdf;
    return file == null ? null : "https://archive.org/download/" + identifier + "/" + file;
  }

  public List<Map<String, Object>> searchGutenberg(String query) {
    JsonNode data = http.get().uri(u -> u.scheme("https").host("gutendex.com").path("/books")
            .queryParam("search", query).queryParam("page_size", 32).build())
        .retrieve().body(JsonNode.class);
    List<Map<String, Object>> out = new ArrayList<>();
    for (JsonNode b : data.path("results")) {
      if (out.size() >= 32) break;
      JsonNode formats = b.path("formats");
      String epub = formats.path("application/epub+zip").asString(null);
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", "g" + b.path("id").asInt());
      m.put("source", "gutenberg");
      m.put("gutenbergId", b.path("id").asInt());
      m.put("title", b.path("title").asString("Unknown Title"));
      m.put("author", b.path("authors").path(0).path("name").asString("Unknown"));
      m.put("category", b.path("subjects").path(0).asString("General"));
      m.put("coverUrl", formats.path("image/jpeg").asString(null));
      m.put("fileUrl", epub);
      m.put("fileFormat", epub != null ? "epub" : null);
      m.put("isExternal", true);
      out.add(m);
    }
    return out;
  }

  public List<Map<String, Object>> searchOpenLibrary(String query, int limit) {
    JsonNode data = http.get().uri(u -> u.scheme("https").host("openlibrary.org").path("/search.json")
            .queryParam("q", query).queryParam("limit", limit)
            .queryParam("fields", "key,title,author_name,cover_i,subject,first_publish_year,isbn").build())
        .retrieve().body(JsonNode.class);
    List<Map<String, Object>> out = new ArrayList<>();
    for (JsonNode d : data.path("docs")) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("source", "openlibrary");
      m.put("openLibraryKey", d.path("key").asString(null));
      m.put("title", d.path("title").asString("Unknown Title"));
      m.put("author", first(d.path("author_name"), "Unknown"));
      m.put("category", first(d.path("subject"), "General"));
      m.put("coverUrl", d.has("cover_i") ? "https://covers.openlibrary.org/b/id/" + d.path("cover_i").asLong() + "-M.jpg" : null);
      m.put("isbn", d.has("isbn") ? first(d.path("isbn"), null) : null);
      m.put("publishedYear", d.has("first_publish_year") ? d.path("first_publish_year").asInt() : null);
      m.put("fileFormat", "external");
      m.put("isExternal", true);
      out.add(m);
    }
    return out;
  }

  private static String first(JsonNode n, String fallback) {
    if (n == null || n.isMissingNode() || n.isNull()) return fallback;
    if (n.isArray()) return n.isEmpty() ? fallback : n.get(0).asString(fallback);
    return n.asString(fallback);
  }

  static List<Map<String, Object>> dedupByIsbnOrTitle(List<Map<String, Object>> items) {
    Map<String, Map<String, Object>> seen = new LinkedHashMap<>();
    for (Map<String, Object> item : items) {
      Object isbn = item.get("isbn");
      Object title = item.get("title");
      String key = (isbn != null ? isbn.toString() : title != null ? title.toString() : "").toLowerCase();
      seen.putIfAbsent(key, item);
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
