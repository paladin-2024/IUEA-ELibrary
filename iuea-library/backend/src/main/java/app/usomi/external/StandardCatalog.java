package app.usomi.external;

import app.usomi.config.AppProperties;
import app.usomi.podcast.FeedParser;
import com.rometools.rome.feed.synd.SyndCategory;
import com.rometools.rome.feed.synd.SyndEnclosure;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import java.net.ConnectException;
import java.net.URI;
import java.net.http.HttpConnectTimeoutException;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Standard Ebooks: classics set with care, with painted covers. Where they have a Gutenberg book, readers
 * get their edition. The full list is for members (STANDARD_EBOOKS_EMAIL); without it we collect the
 * newest releases, which are open to everyone.
 */
@Component
public class StandardCatalog {
  private static final Logger log = LoggerFactory.getLogger(StandardCatalog.class);
  private static final String FEEDS = "https://standardebooks.org/feeds/atom/";

  /** "The Time Machine: An Invention" and "Time Machine" are the same work. */
  private static final String SAME_TITLE = "regexp_replace(regexp_replace(regexp_replace(lower(%s.title), "
      + "'\\s*[:;(/].*$', ''), '^(the|a|an)\\s+', ''), '[^[:alnum:]]+', '', 'g')";

  private static final String LINK = """
      update "StandardBook" b set "gutenbergId" = m.gid from (
        select distinct on (gid) id, gid from (
          select distinct on (s.id) s.id, c.id as gid, c.classic
          from "StandardBook" s join "CatalogBook" c on %s = %s
          where c.language = 'en' and c.authors <> ''
            and lower(s.author) like '%%' || lower(split_part(c.authors, ',', 1))
          order by s.id, c.classic desc, c.id) best
        order by gid, id) m
      where b.id = m.id""".formatted(SAME_TITLE.formatted("s"), SAME_TITLE.formatted("c"));

  /** A new file has different positions, so a book someone has started keeps the one they know. */
  private static final String UPGRADE_FILES = """
      update "Book" b set "fileUrl" = s."fileUrl", description = coalesce(nullif(b.description, ''), s.description)
      from "StandardBook" s
      where s."gutenbergId" = b."gutenbergId" and b."fileKey" is null and b."fileUrl" like 'https://www.gutenberg.org/%'
        and not exists (select 1 from "UserProgress" p where p."bookId" = b.id
          and (p."percentComplete" > 0 or p."currentCfi" is not null or p."isDownloaded" or p.highlights <> '[]'))""";

  private static final String UPGRADE_COVERS = """
      update "Book" b set "coverUrl" = s."coverUrl" from "StandardBook" s
      where s."gutenbergId" = b."gutenbergId" and s."coverUrl" is not null and b."coverUrl" like 'https://www.gutenberg.org/%'""";

  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final FeedParser feeds;
  private final String member;

  public StandardCatalog(JdbcTemplate jdbc, TransactionTemplate tx, FeedParser feeds, AppProperties props) {
    this.jdbc = jdbc;
    this.tx = tx;
    this.feeds = feeds;
    this.member = props.standardEbooksEmail();
  }

  /** On any failure the copy we have stays. */
  public void refresh() {
    boolean full = member != null && !member.isBlank();
    try {
      String login = full ? "Basic " + Base64.getEncoder().encodeToString((member.trim() + ":").getBytes(StandardCharsets.UTF_8)) : null;
      SyndFeed feed = fetch(FEEDS + (full ? "all" : "new-releases"), login);
      log.info("[catalog] {} Standard Ebooks editions", load(feed, full));
    } catch (Exception e) {
      log.warn("[catalog] Standard Ebooks refresh failed, keeping the current copy: {}", e.getMessage());
    }
  }

  /** A slow first address lookup uses up the connection time, so try again. */
  private SyndFeed fetch(String url, String login) throws Exception {
    for (int attempt = 1; ; attempt++) {
      try {
        return feeds.fetch(url, Duration.ofMinutes(2), login);
      } catch (HttpConnectTimeoutException | ConnectException e) {
        if (attempt == 3) throw e;
      }
    }
  }

  int load(SyndFeed feed, boolean full) {
    List<Object[]> rows = feed.getEntries().stream().map(StandardCatalog::row).filter(r -> r != null).toList();
    return tx.execute(status -> {
      int before = size();
      if (full) jdbc.update("delete from \"StandardBook\"");
      jdbc.batchUpdate("""
          insert into "StandardBook" (id, title, author, description, topic, "coverUrl", "fileUrl", search)
          values (?, ?, ?, ?, ?, ?, ?, setweight(to_tsvector('simple', ?), 'A') || setweight(to_tsvector('simple', ?), 'B'))
          on conflict (id) do update set title = excluded.title, author = excluded.author, description = excluded.description,
            topic = excluded.topic, "coverUrl" = excluded."coverUrl", "fileUrl" = excluded."fileUrl", search = excluded.search""", rows);
      int after = size();
      if (after < before / 2) throw new IllegalStateException("only " + after + " books, had " + before);
      link();
      return after;
    });
  }

  /** Also run when Gutenberg's list changes, since that is what editions are matched against. */
  public void link() {
    tx.executeWithoutResult(status -> {
      jdbc.update("update \"StandardBook\" set \"gutenbergId\" = null");
      jdbc.update(LINK);
      jdbc.update(UPGRADE_FILES);
      jdbc.update(UPGRADE_COVERS);
    });
  }

  public int size() {
    return jdbc.queryForObject("select count(*) from \"StandardBook\"", Integer.class);
  }

  /** Books Gutenberg does not have; the others come up as editions of the Gutenberg book. */
  List<Map<String, Object>> searchOthers(String query, int limit) {
    String words = GutenbergCatalog.prefixQuery(query);
    if (words.isEmpty()) return List.of();
    return books("\"gutenbergId\" is null and search @@ to_tsquery('simple', ?) limit ?", words, limit);
  }

  public Map<String, Object> byId(String id) {
    return books("id = ?", id).stream().findFirst().orElse(null);
  }

  /** Only a link that is in our own list counts, so an app cannot attach a file of its choosing. */
  Map<String, Object> byFile(String fileUrl) {
    return books("\"fileUrl\" = ?", fileUrl).stream().findFirst().orElse(null);
  }

  private List<Map<String, Object>> books(String where, Object... args) {
    return jdbc.query("select * from \"StandardBook\" where " + where, (r, i) -> {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", r.getString("id"));
      m.put("source", "standard");
      m.put("title", r.getString("title"));
      m.put("author", r.getString("author"));
      m.put("description", r.getString("description"));
      m.put("category", r.getString("topic"));
      m.put("languages", List.of("English"));
      m.put("coverUrl", r.getString("coverUrl"));
      m.put("fileUrl", r.getString("fileUrl"));
      m.put("fileFormat", "epub");
      m.put("isExternal", true);
      return m;
    }, args);
  }

  private static Object[] row(SyndEntry e) {
    String epub = null;
    for (SyndEnclosure f : e.getEnclosures()) {
      // "_advanced" files need an e-reader with full EPUB 3 support.
      if (epub == null && "application/epub+zip".equals(f.getType()) && !f.getUrl().contains("_advanced")) epub = f.getUrl();
    }
    if (epub == null || !"standardebooks.org".equals(URI.create(epub).getHost())) return null;
    String id = "se_" + URI.create(e.getUri()).getPath().replaceFirst("^/ebooks/", "").replace('/', '_');
    List<String> authors = new ArrayList<>();
    e.getAuthors().forEach(a -> authors.add(a.getName()));
    String author = authors.isEmpty() ? "Unknown" : authors.get(0);
    String cover = e.getForeignMarkup().stream().filter(m -> "thumbnail".equals(m.getName())).map(m -> m.getAttributeValue("url")).findFirst().orElse(null);
    String subjects = e.getCategories().stream().map(SyndCategory::getName).collect(Collectors.joining("|"));
    return new Object[] {id, e.getTitle(), author, FeedParser.text(e), topic(subjects), cover, epub, e.getTitle(), String.join(" ", authors)};
  }

  /** Their subjects as our topics. */
  static String topic(String subjects) {
    if (subjects.contains("Philosophy")) return "Philosophy";
    if (subjects.matches(".*\\b(Memoir|Autobiography|Biography|Travel)\\b.*")) return "History";
    return subjects.contains("Nonfiction") ? "General" : "Fiction";
  }
}
