package app.usomi.external;

import java.io.IOException;
import java.io.InputStream;
import java.io.UncheckedIOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;
import java.util.zip.GZIPInputStream;
import org.postgresql.PGConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.ConnectionCallback;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

/**
 * Project Gutenberg's official weekly catalogue, searched in our own database. It replaces the
 * Gutendex API, a volunteer-run mirror that is slow and sometimes down.
 */
@Component
public class GutenbergCatalog {
  private static final Logger log = LoggerFactory.getLogger(GutenbergCatalog.class);
  private static final URI SOURCE = URI.create("https://www.gutenberg.org/cache/epub/feeds/pg_catalog.csv.gz");

  /** Gutenberg shelves to app topics. First match wins, so a novel about a war is fiction, not history. */
  private static final String FILL = """
      insert into "CatalogBook"
      select id::int, regexp_replace(title, '\\s*\\n\\s*', ': ', 'g'), coalesce(authors, ''), split_part(language, ';', 1),
        case
          when shelves ~ 'Category: (Novels|Short Stories|Poetry|Plays|Romance|Adventure|Science-Fiction|Crime|Mythology|Children|Humour)' then 'Fiction'
          when shelves ~ 'Category: Law' then 'Law'
          when shelves ~ 'Category: (Health|Nutrition|Psychiatry|Drugs)' then 'Health'
          when shelves ~ 'Category: (Business|Economics)' then 'Business'
          when shelves ~ 'Category: Engineering' then 'Technology'
          when shelves ~ 'Category: Philosophy' then 'Philosophy'
          when shelves ~ 'Category: Teaching' then 'Education'
          when shelves ~ 'Category: (Science -|Mathematics|Nature|Environmental)' then 'Science'
          when shelves ~ 'Category: (Art|Music|Architecture|Fashion)' then 'Arts'
          when shelves ~ 'Category: (History|Archaeology|Biographies)' then 'History'
          when shelves ~ 'Literature' then 'Fiction'
          else 'General'
        end,
        coalesce(shelves ~ 'Best Books Ever|Harvard Classics|Banned Books', false),
        setweight(to_tsvector('simple', title), 'A') || setweight(to_tsvector('simple', coalesce(authors, '')), 'B')
          || setweight(to_tsvector('simple', coalesce(subjects, '')), 'D')
      from incoming where type = 'Text' and title <> ''""";

  private final JdbcTemplate jdbc;
  private final TransactionTemplate tx;
  private final HttpClient http;

  public GutenbergCatalog(JdbcTemplate jdbc, TransactionTemplate tx, HttpClient http) {
    this.jdbc = jdbc;
    this.tx = tx;
    this.http = http;
  }

  public int size() {
    return jdbc.queryForObject("select count(*) from \"CatalogBook\"", Integer.class);
  }

  /** Downloads and swaps in the latest catalogue. On any failure the copy we have stays. */
  public void refresh() {
    try {
      var req = HttpRequest.newBuilder(SOURCE).timeout(Duration.ofMinutes(5)).build();
      var res = http.send(req, HttpResponse.BodyHandlers.ofInputStream());
      try (InputStream body = res.body()) {
        if (res.statusCode() != 200) throw new IOException("HTTP " + res.statusCode());
        log.info("[catalog] {} Gutenberg books", load(new GZIPInputStream(body)));
      }
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
    } catch (IOException | RuntimeException e) {
      log.warn("[catalog] refresh failed, keeping the current copy: {}", e.getMessage());
    }
  }

  int load(InputStream csv) {
    return tx.execute(status -> {
      jdbc.execute("create temp table incoming (id text, type text, issued text, title text, language text, "
          + "authors text, subjects text, locc text, shelves text) on commit drop");
      jdbc.execute((ConnectionCallback<Long>) con -> {
        try {
          return con.unwrap(PGConnection.class).getCopyAPI()
              .copyIn("copy incoming from stdin with (format csv, header, encoding 'UTF8')", csv);
        } catch (IOException e) {
          throw new UncheckedIOException(e);
        }
      });
      int before = jdbc.update("delete from \"CatalogBook\"");
      int after = jdbc.update(FILL);
      if (after < before / 2) throw new IllegalStateException("only " + after + " books, had " + before);
      return after;
    });
  }

  /** Every word must match the start of a word in the title, author or subject. */
  public List<Map<String, Object>> search(String query, int limit) {
    String words = prefixQuery(query);
    if (words.isEmpty()) return List.of();
    return books("""
        , to_tsquery('simple', ?) t where search @@ t
        order by ts_rank('{0.02,0.2,0.5,1}', search, t, 1) * (case when classic then 3 else 1 end)
          * (case when language = 'en' then 2 else 1 end) * (case when "fileUrl" is not null then 2 else 1 end) desc, id limit ?""", words, limit);
  }

  static String prefixQuery(String query) {
    return Arrays.stream(query.toLowerCase(Locale.ROOT).split("[^\\p{L}\\p{N}]+"))
        .filter(w -> !w.isEmpty()).map(w -> w + ":*").collect(Collectors.joining(" & "));
  }

  public List<Map<String, Object>> classics(int limit) {
    return books(" where classic and language = 'en' and topic = 'Fiction' order by id limit ?", limit);
  }

  public Map<String, Object> byId(int id) {
    return books(" where id = ?", id).stream().findFirst().orElse(null);
  }

  /** With the Standard Ebooks edition's file, cover and description when there is one. */
  private List<Map<String, Object>> books(String rest, Object... args) {
    return jdbc.query("""
        select id, title, authors, language, topic, description, "coverUrl", "fileUrl" from (
          select c.*, s.description, s."coverUrl", s."fileUrl"
          from "CatalogBook" c left join "StandardBook" s on s."gutenbergId" = c.id) book""" + rest, (r, i) -> {
      int id = r.getInt("id");
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", "g" + id);
      m.put("source", "gutenberg");
      m.put("gutenbergId", id);
      m.put("title", r.getString("title"));
      m.put("author", CatalogClient.personName(r.getString("authors").split(";")[0]));
      m.put("category", r.getString("topic"));
      m.put("languages", List.of(CatalogClient.languageName(r.getString("language"))));
      m.put("description", r.getString("description"));
      m.put("coverUrl", Objects.requireNonNullElse(r.getString("coverUrl"), "https://www.gutenberg.org/cache/epub/" + id + "/pg" + id + ".cover.medium.jpg"));
      m.put("fileUrl", Objects.requireNonNullElse(r.getString("fileUrl"), "https://www.gutenberg.org/ebooks/" + id + ".epub3.images"));
      m.put("fileFormat", "epub");
      m.put("isExternal", true);
      return m;
    }, args);
  }
}
