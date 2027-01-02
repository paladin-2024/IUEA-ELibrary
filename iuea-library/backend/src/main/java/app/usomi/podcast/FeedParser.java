package app.usomi.podcast;

import app.usomi.config.WebConfig;
import com.rometools.rome.feed.synd.SyndEnclosure;
import com.rometools.rome.feed.synd.SyndEntry;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import com.rometools.rome.io.XmlReader;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import org.jdom2.Element;
import org.springframework.stereotype.Component;

/** RSS fetching + parsing (ROME) with the iTunes tags we use. */
@Component
public class FeedParser {
  private final HttpClient http;

  public FeedParser(HttpClient http) {
    this.http = http;
  }

  public SyndFeed fetch(String url, Duration timeout) throws Exception {
    return fetch(url, timeout, null);
  }

  /** {@code login} is an Authorization header for members-only feeds, or null. */
  public SyndFeed fetch(String url, Duration timeout, String login) throws Exception {
    HttpRequest.Builder req = HttpRequest.newBuilder(URI.create(url)).timeout(timeout).header("User-Agent", WebConfig.USER_AGENT);
    if (login != null) req.header("Authorization", login);
    HttpResponse<InputStream> res = http.send(req.build(), HttpResponse.BodyHandlers.ofInputStream());
    if (res.statusCode() >= 300) throw new IllegalStateException("HTTP " + res.statusCode());
    try (InputStream in = res.body()) {
      SyndFeedInput input = new SyndFeedInput();
      input.setAllowDoctypes(false);
      return input.build(new XmlReader(in));
    }
  }

  public static String itunes(List<Element> markup, String name) {
    for (Element e : markup) {
      if (name.equals(e.getName()) && e.getNamespacePrefix().equals("itunes")) {
        String href = e.getAttributeValue("href");
        return href != null ? href : e.getTextTrim();
      }
    }
    return null;
  }

  public static String audioUrl(SyndEntry e) {
    for (SyndEnclosure enc : e.getEnclosures()) if (enc.getUrl() != null && !enc.getUrl().isBlank()) return enc.getUrl();
    return null;
  }

  public static String coverOf(SyndFeed feed) {
    String it = itunes(feed.getForeignMarkup(), "image");
    if (it != null) return it;
    return feed.getImage() != null ? feed.getImage().getUrl() : "";
  }

  /** "1:02:03", "12:34" or plain seconds. */
  public static int durationSecs(String raw) {
    if (raw == null || raw.isBlank()) return 0;
    try {
      String[] p = raw.trim().split(":");
      if (p.length == 3) return Integer.parseInt(p[0]) * 3600 + Integer.parseInt(p[1]) * 60 + (int) Double.parseDouble(p[2]);
      if (p.length == 2) return Integer.parseInt(p[0]) * 60 + (int) Double.parseDouble(p[1]);
      return (int) Double.parseDouble(raw.trim());
    } catch (NumberFormatException e) {
      return 0;
    }
  }

  public static String text(SyndEntry e) {
    if (e.getDescription() != null && e.getDescription().getValue() != null) {
      return e.getDescription().getValue().replaceAll("<[^>]+>", "").trim();
    }
    String summary = itunes(e.getForeignMarkup(), "summary");
    return summary == null ? "" : summary;
  }
}
