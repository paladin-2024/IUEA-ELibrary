package app.usomi.podcast;

import app.usomi.config.Caches;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** RSS sync for stored podcasts + the live iTunes discovery feed (port of podcast.service.js/controller). */
@Service
public class PodcastService {
  private static final Logger log = LoggerFactory.getLogger(PodcastService.class);
  private static final long LIVE_BUDGET_MS = 6000;

  public static final List<String[]> SEED_FEEDS = List.of(
      new String[] {"https://feeds.simplecast.com/9EE3yXkq", "General"},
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
  private final ExecutorService pool = Executors.newVirtualThreadPerTaskExecutor();

  public PodcastService(PodcastRepository podcasts, FeedParser feeds, RestClient http) {
    this.podcasts = podcasts;
    this.feeds = feeds;
    this.http = http;
  }

  /** Parse + upsert one feed. Returns the stored podcast, or null if the feed failed. */
  public Podcast sync(String rssUrl, String category, String language) {
    try {
      SyndFeed feed = feeds.fetch(rssUrl, Duration.ofSeconds(15));
      Podcast p = podcasts.findByRssUrl(rssUrl).orElseGet(Podcast::new);
      p.rssUrl = rssUrl;
      p.title = feed.getTitle() != null ? feed.getTitle() : "Unknown Podcast";
      p.description = feed.getDescription() != null ? feed.getDescription() : "";
      String host = FeedParser.itunes(feed.getForeignMarkup(), "author");
      p.hostName = host != null ? host : feed.getAuthor() != null ? feed.getAuthor() : "";
      p.coverUrl = FeedParser.coverOf(feed);
      p.category = category != null ? category : "Education";
      p.language = language != null ? language : "English";
      List<Map<String, Object>> eps = new ArrayList<>();
      for (SyndEntry e : feed.getEntries()) {
        if (eps.size() >= 50) break;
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
      p.episodes = eps;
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

  public record Live(List<Map<String, Object>> episodes, List<String> categories) {}

  /** iTunes search + first episodes of the top feeds. Cached 30 min (Express re-fetched on every call). */
  @Cacheable(cacheNames = Caches.LIVE_PODCASTS, key = "#term + '|' + #category", unless = "#result.episodes().isEmpty()")
  public Live live(String term, String category) {
    try {
      JsonNode data = http.get().uri(u -> u.scheme("https").host("itunes.apple.com").path("/search")
              .queryParam("term", term).queryParam("media", "podcast").queryParam("entity", "podcast")
              .queryParam("limit", 12).queryParam("lang", "en_us").build())
          .retrieve().body(JsonNode.class);
      List<JsonNode> top = new ArrayList<>();
      for (JsonNode r : data.path("results")) if (top.size() < 8) top.add(r);
      if (top.isEmpty()) return new Live(List.of(), List.of("All"));

      List<CompletableFuture<List<Map<String, Object>>>> jobs = new ArrayList<>();
      for (JsonNode p : top) {
        String cat = !"All".equals(category) ? category : p.path("primaryGenreName").asString("Education");
        String cover = p.path("artworkUrl600").asString(p.path("artworkUrl100").asString(null));
        jobs.add(CompletableFuture.supplyAsync(() -> episodes(p.path("feedUrl").asString(null),
            p.path("collectionName").asString(""), p.path("artistName").asString(""), cover, cat), pool));
      }
      try {
        CompletableFuture.allOf(jobs.toArray(CompletableFuture[]::new)).get(LIVE_BUDGET_MS, TimeUnit.MILLISECONDS);
      } catch (Exception ignored) {
        // keep the feeds that answered in time
      }
      List<Map<String, Object>> all = new ArrayList<>();
      for (var j : jobs) all.addAll(j.getNow(List.of()));

      LinkedHashSet<String> cats = new LinkedHashSet<>();
      for (JsonNode p : top) if (p.hasNonNull("primaryGenreName") && cats.size() < 8) cats.add(p.path("primaryGenreName").asString());
      List<String> categories = new ArrayList<>();
      categories.add("All");
      categories.addAll(cats);

      List<Map<String, Object>> filtered = all;
      if (category != null && !"All".equals(category)) {
        filtered = all.stream().filter(ep -> category.equals(ep.get("category"))
            || String.valueOf(ep.get("series")).toLowerCase().contains(category.toLowerCase())).toList();
      }
      List<Map<String, Object>> out = filtered.isEmpty() ? all : filtered;
      return new Live(out.subList(0, Math.min(30, out.size())), categories);
    } catch (RuntimeException e) {
      log.debug("[podcasts] live fetch failed: {}", e.getMessage());
      return new Live(List.of(), List.of("All"));
    }
  }

  private List<Map<String, Object>> episodes(String feedUrl, String name, String publisher, String cover, String category) {
    if (feedUrl == null) return List.of();
    try {
      SyndFeed feed = feeds.fetch(feedUrl, Duration.ofSeconds(6));
      List<Map<String, Object>> out = new ArrayList<>();
      List<SyndEntry> entries = feed.getEntries();
      for (int i = 0; i < Math.min(5, entries.size()); i++) {
        SyndEntry e = entries.get(i);
        String audio = FeedParser.audioUrl(e);
        if (audio == null) continue;
        String id = (feedUrl + "-" + i).replaceAll("[^a-zA-Z0-9]", "");
        id = id.substring(0, Math.min(32, id.length()));
        int secs = FeedParser.durationSecs(FeedParser.itunes(e.getForeignMarkup(), "duration"));
        if (secs == 0) secs = seededNum(name + i, 3600, 600);
        String author = FeedParser.itunes(e.getForeignMarkup(), "author");
        String epImage = FeedParser.itunes(e.getForeignMarkup(), "image");
        String epNum = FeedParser.itunes(e.getForeignMarkup(), "episode");
        Map<String, Object> ep = new LinkedHashMap<>();
        ep.put("id", id);
        ep.put("title", e.getTitle() != null && !e.getTitle().isBlank() ? e.getTitle() : name + " — Episode " + (i + 1));
        ep.put("author", author != null ? author : publisher);
        ep.put("hostName", author != null ? author : publisher);
        ep.put("description", FeedParser.text(e));
        ep.put("coverUrl", epImage != null ? epImage : cover);
        ep.put("audioUrl", audio);
        ep.put("duration", secs);
        ep.put("durationFormatted", (secs / 60) + ":" + String.format("%02d", secs % 60));
        ep.put("category", category);
        ep.put("plays", seededNum(id + "plays", 80000, 500));
        ep.put("featured", i == 0);
        if (epNum != null && epNum.matches("\\d+")) ep.put("episodeNumber", Integer.parseInt(epNum));
        ep.put("series", name);
        ep.put("publishedAt", (e.getPublishedDate() != null ? e.getPublishedDate().toInstant() : Instant.now()).toString());
        ep.put("isExternal", true);
        out.add(ep);
      }
      return out;
    } catch (Exception e) {
      return List.of();
    }
  }

  /** Deterministic pseudo-number from a string, identical to the JS seededNum. */
  static int seededNum(String seed, int max, int min) {
    int hash = 0;
    for (int i = 0; i < seed.length(); i++) hash = hash * 31 + seed.charAt(i);
    return min + (int) (Math.abs((long) hash) % (max - min));
  }
}
