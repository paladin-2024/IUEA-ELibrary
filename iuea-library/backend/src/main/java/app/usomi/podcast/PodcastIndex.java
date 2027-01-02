package app.usomi.podcast;

import app.usomi.config.AppProperties;
import app.usomi.config.WebConfig;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.ObjectNode;

/** Trending shows from podcastindex.org. Off without a key. Its terms forbid permanent copies: results are only cached. */
@Component
public class PodcastIndex {
  private static final Logger log = LoggerFactory.getLogger(PodcastIndex.class);

  private final RestClient http;
  private final JsonMapper json;
  private final AppProperties.PodcastIndex login;

  public PodcastIndex(RestClient http, JsonMapper json, AppProperties props) {
    this.http = http;
    this.json = json;
    this.login = props.podcastIndex();
  }

  /**
   * Shaped like Apple's results, whose ids we use for shows. Never throws.
   * shortcut: English shows that are also on Apple, drop both limits when readers ask for other languages.
   */
  List<JsonNode> trending(String topic) {
    List<JsonNode> shows = new ArrayList<>();
    if (login == null || !login.configured()) return shows;
    try {
      String now = Long.toString(Instant.now().getEpochSecond());
      JsonNode found = json.readTree(http.get()
          .uri("https://api.podcastindex.org/api/1.0/podcasts/trending?max=10&lang=en&cat={c}", topic)
          .header("User-Agent", WebConfig.USER_AGENT)
          .header("X-Auth-Key", login.key()).header("X-Auth-Date", now)
          .header("Authorization", sha1(login.key() + login.secret() + now))
          .retrieve().body(String.class));
      for (JsonNode f : found.path("feeds")) {
        if (f.path("itunesId").asLong(0) == 0) continue;
        ObjectNode show = json.createObjectNode();
        show.put("collectionId", f.path("itunesId").asLong());
        show.put("collectionName", f.path("title").asString(""));
        show.put("artistName", f.path("author").asString(""));
        show.put("feedUrl", f.path("url").asString(""));
        show.put("artworkUrl600", f.path("artwork").asString(f.path("image").asString("")));
        show.put("primaryGenreName", topic);
        shows.add(show);
      }
    } catch (RuntimeException e) {
      log.warn("[podcasts] Podcast Index is unavailable: {}", e.getMessage());
    }
    return shows;
  }

  static String sha1(String text) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-1").digest(text.getBytes(StandardCharsets.UTF_8)));
    } catch (NoSuchAlgorithmException e) {
      throw new IllegalStateException(e);
    }
  }
}
