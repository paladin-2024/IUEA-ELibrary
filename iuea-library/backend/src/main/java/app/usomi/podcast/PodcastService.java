package app.usomi.podcast;

import app.usomi.config.Caches;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import java.util.stream.Stream;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** RSS sync for stored podcasts, plus discovery from Apple's charts and search and Podcast Index's trending shows. */
@Service
public class PodcastService {
  private static final Logger log = LoggerFactory.getLogger(PodcastService.class);
  private static final long LIVE_BUDGET_MS = 6000;

  /** App topics and their Apple Podcasts genre. */
  static final Map<String, Integer> GENRES = new LinkedHashMap<>();
  static {
    GENRES.put("Books", 1482);
    GENRES.put("History", 1487);
    GENRES.put("Science", 1533);
    GENRES.put("Technology", 1318);
    GENRES.put("Business", 1321);
    GENRES.put("Education", 1304);
    GENRES.put("Philosophy", 1443);
    GENRES.put("Health", 1512);
    GENRES.put("Arts", 1301);
  }

  public static final List<String> CATEGORIES = Stream.concat(Stream.of("All"), GENRES.keySet().stream()).toList();

  public static final List<String[]> SEED_FEEDS = List.of(
      new String[] {"https://rss.art19.com/freakonomics-radio", "Economics"},
      new String[] {"https://podcasts.files.bbci.co.uk/p01f0vzr.rss", "Philosophy"},
      new String[] {"https://feeds.megaphone.fm/TPG6175446888", "Education"},
      new String[] {"https://feeds.megaphone.fm/HSW7835889991", "Business"},
      new String[] {"https://feeds.megaphone.fm/stuffyoushouldknow", "Science"},
      new String[] {"https://feeds.feedburner.com/TheHistoryOfRome", "History"},
      new String[] {"https://lexfridman.com/feed/podcast/", "Technology"});

  private final PodcastRepository podcasts;
  private final FeedParser feeds;
  private final RestClient http;
  private final JsonMapper json;
  private final PodcastIndex index;
  private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

  public PodcastService(PodcastRepository podcasts, FeedParser feeds, RestClient http, JsonMapper json, PodcastIndex index) {
    this.podcasts = podcasts;
    this.feeds = feeds;
    this.http = http;
    this.json = json;
    this.index = index;
  }

  /** Parse + upsert one feed. Returns the stored podcast, or null if the feed failed. */
  public Podcast sync(String rssUrl, String category, String language) {
    return sync(rssUrl, category, language, null);
  }

  private Podcast sync(String rssUrl, String category, String language, String newId) {
    try {
      SyndFeed feed = feeds.fetch(rssUrl, Duration.ofSeconds(15));
      Podcast p = podcasts.findByRssUrl(rssUrl).orElseGet(Podcast::new);
      if (p.id == null) p.id = newId;
      p.rssUrl = rssUrl;
      p.title = feed.getTitle() != null ? feed.getTitle() : "Unknown Podcast";
      p.description = feed.getDescription() != null ? feed.getDescription() : "";
      String host = FeedParser.itunes(feed.getForeignMarkup(), "author");
      p.hostName = host != null ? host : feed.getAuthor() != null ? feed.getAuthor() : "";
      p.coverUrl = FeedParser.coverOf(feed);
      p.category = category != null ? category : "Education";
      p.language = language != null ? language : "English";
      p.episodes = episodes(feed, 50);
      p.lastFetched = Instant.now();
      p.isActive = true;
      Podcast saved = podcasts.save(p);
      log.info("[podcasts] synced {}", saved.title);
      return saved;
    } catch (Exception e) {
      log.warn("[podcasts] failed to sync {}: {}", rssUrl, e.getMessage());
      return null;
    }
  }

  public void syncAll() {
    List<Podcast> active = podcasts.findByIsActiveTrue();
    log.info("[podcasts] syncing {} feeds", active.size());
    List<CompletableFuture<?>> jobs = new ArrayList<>();
    for (Podcast p : active) jobs.add(CompletableFuture.runAsync(() -> sync(p.rssUrl, p.category, p.language), pool));
    CompletableFuture.allOf(jobs.toArray(CompletableFuture[]::new)).join();
  }

  public void seedIfMissing() {
    for (String[] f : SEED_FEEDS) {
      if (podcasts.findByRssUrl(f[0]).isEmpty()) pool.submit(() -> sync(f[0], f[1], "English"));
    }
  }

  public record Live(List<Map<String, Object>> shows, List<String> categories) {}

  /**
   * Shows people actually listen to: Apple's chart and what is trending for a topic, or a search when there is a term.
   * shortcut: US chart only, add a country setting when readers ask for local shows.
   */
  @Cacheable(cacheNames = Caches.LIVE_PODCASTS, key = "#term + '|' + #category", unless = "#result.shows().isEmpty()")
  public Live live(String term, String category) {
    try {
      return new Live(find(term, category), CATEGORIES);
    } catch (RuntimeException e) {
      log.warn("[podcasts] no charts right now: {}", e.getMessage());
      return new Live(List.of(), CATEGORIES);
    }
  }

  /** Like {@link #live}, but an outage throws, so the admin is not told that nothing matched. */
  public List<Map<String, Object>> find(String term, String category) {
    List<JsonNode> found = new ArrayList<>();
    if (term.isBlank()) found.addAll(popular(GENRES.containsKey(category) ? category : "Books"));
    else searchShows(term).path("results").forEach(found::add);
    List<CompletableFuture<Map<String, Object>>> jobs = new ArrayList<>();
    for (JsonNode show : found) {
      jobs.add(CompletableFuture.supplyAsync(() -> toShow(show, category), pool)
          .completeOnTimeout(null, LIVE_BUDGET_MS, TimeUnit.MILLISECONDS));
    }
    return jobs.stream().map(CompletableFuture::join).filter(Objects::nonNull).toList();
  }

  /** A show found online by its "itunes123" id, or null. */
  @Cacheable(cacheNames = Caches.LIVE_PODCASTS, key = "#id", unless = "#result == null")
  public Map<String, Object> show(String id) {
    JsonNode show = lookup(appleId(id)).path("results").path(0);
    return show.isMissingNode() ? null : toShow(show, "All");
  }

  /** Stores an online show, so it can be followed and its feed kept in sync. */
  public Podcast adopt(String id) {
    JsonNode show = lookup(appleId(id)).path("results").path(0);
    String feed = show.path("feedUrl").asString(null);
    return feed == null ? null : sync(feed, topicOf(show), "English", id);
  }

  public static boolean isOnline(String id) {
    return id.matches("itunes\\d{1,15}");
  }

  private static String appleId(String id) {
    return id.substring("itunes".length());
  }

  /** Apple's chart, then shows only Podcast Index has. Either one can be down without emptying the page. */
  private List<JsonNode> popular(String topic) {
    var trending = CompletableFuture.supplyAsync(() -> index.trending(topic), pool);
    Map<Long, JsonNode> shows = new LinkedHashMap<>();
    RuntimeException outage = null;
    try {
      chart(GENRES.get(topic)).path("results").forEach(s -> shows.put(s.path("collectionId").asLong(), s));
    } catch (RuntimeException e) {
      outage = e;
    }
    trending.join().forEach(s -> shows.putIfAbsent(s.path("collectionId").asLong(), s));
    if (shows.isEmpty() && outage != null) throw outage;
    return List.copyOf(shows.values());
  }

  private JsonNode chart(int genre) {
    JsonNode chart = apple("https://itunes.apple.com/us/rss/toppodcasts/limit=10/genre={g}/json", genre);
    List<String> ids = new ArrayList<>();
    for (JsonNode e : chart.path("feed").path("entry")) {
      ids.add(e.path("id").path("attributes").path("im:id").asString());
    }
    return lookup(String.join(",", ids));
  }

  private JsonNode lookup(String ids) {
    return apple("https://itunes.apple.com/lookup?id={ids}", ids);
  }

  private JsonNode searchShows(String term) {
    return apple("https://itunes.apple.com/search?media=podcast&entity=podcast&limit=10&term={t}", term);
  }

  /** Apple labels its JSON text/javascript, which Spring will not convert by itself. */
  private JsonNode apple(String url, Object arg) {
    return json.readTree(http.get().uri(url, arg).retrieve().body(String.class));
  }

  /** Apple's genres on the show itself, as one of our topics. */
  private static String topicOf(JsonNode show) {
    for (JsonNode g : show.path("genreIds")) {
      for (var e : GENRES.entrySet()) if (g.asString().equals(e.getValue().toString())) return e.getKey();
    }
    return show.path("primaryGenreName").asString("General");
  }

  private Map<String, Object> toShow(JsonNode show, String category) {
    String feedUrl = show.path("feedUrl").asString(null);
    if (feedUrl == null) return null;
    try {
      SyndFeed feed = feeds.fetch(feedUrl, Duration.ofSeconds(6));
      List<Map<String, Object>> episodes = episodes(feed, 20);
      if (episodes.isEmpty()) return null;
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", "itunes" + show.path("collectionId").asLong());
      m.put("title", show.path("collectionName").asString(""));
      m.put("author", show.path("artistName").asString(""));
      m.put("description", feed.getDescription() == null ? "" : feed.getDescription().replaceAll("<[^>]+>", "").trim());
      m.put("coverUrl", show.path("artworkUrl600").asString(show.path("artworkUrl100").asString("")));
      m.put("category", GENRES.containsKey(category) ? category : topicOf(show));
      m.put("rssUrl", feedUrl);
      m.put("episodes", episodes);
      m.put("isExternal", true);
      return m;
    } catch (Exception e) {
      log.debug("[podcasts] skipped {}: {}", feedUrl, e.getMessage());
      return null;
    }
  }

  private static List<Map<String, Object>> episodes(SyndFeed feed, int max) {
    List<Map<String, Object>> eps = new ArrayList<>();
    for (SyndEntry e : feed.getEntries()) {
      if (eps.size() >= max) break;
      String audio = FeedParser.audioUrl(e);
      if (audio == null) continue;
      Map<String, Object> ep = new LinkedHashMap<>();
      ep.put("title", e.getTitle() != null ? e.getTitle() : "");
      ep.put("description", FeedParser.text(e));
      ep.put("audioUrl", audio);
      ep.put("duration", FeedParser.durationSecs(FeedParser.itunes(e.getForeignMarkup(), "duration")));
      if (e.getPublishedDate() != null) ep.put("publishDate", e.getPublishedDate().toInstant().toString());
      eps.add(ep);
    }
    return eps;
  }
}
