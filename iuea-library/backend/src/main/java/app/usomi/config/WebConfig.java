package app.usomi.config;

import com.github.benmanes.caffeine.cache.Caffeine;
import java.net.http.HttpClient;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Map;
import org.springframework.cache.CacheManager;
import org.springframework.cache.caffeine.CaffeineCacheManager;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import org.springframework.web.servlet.config.annotation.ResourceHandlerRegistry;
import org.springframework.web.servlet.config.annotation.WebMvcConfigurer;

@Configuration
public class WebConfig implements WebMvcConfigurer {
  public static final String USER_AGENT = "Usomi/1.0 (+digital library)";

  private final AppProperties props;

  public WebConfig(AppProperties props) {
    this.props = props;
  }

  /** Local-dev fallback storage (when R2 is not configured), same /uploads path as Express. */
  @Override
  public void addResourceHandlers(ResourceHandlerRegistry registry) {
    String dir = Path.of(props.uploadsDir()).toAbsolutePath().toUri().toString();
    registry.addResourceHandler("/uploads/**").addResourceLocations(dir.endsWith("/") ? dir : dir + "/");
  }

  @Bean
  HttpClient httpClient() {
    return HttpClient.newBuilder()
        .connectTimeout(Duration.ofSeconds(5))
        .followRedirects(HttpClient.Redirect.NORMAL)
        .build();
  }

  /** Shared outbound client: short timeouts so one slow third party can't stall a request thread. */
  @Bean
  RestClient restClient(RestClient.Builder builder, HttpClient httpClient) {
    var factory = new JdkClientHttpRequestFactory(httpClient);
    factory.setReadTimeout(Duration.ofSeconds(8));
    return builder.requestFactory(factory).defaultHeader("User-Agent", USER_AGENT).build();
  }

  /** Per-cache TTLs. These replace the Express behaviour of calling third parties on every request. */
  @Bean
  CacheManager cacheManager() {
    CaffeineCacheManager mgr = new CaffeineCacheManager();
    Map<String, Duration> ttl = Map.of(
        Caches.FEATURED, Duration.ofMinutes(5),
        Caches.EXTERNAL_SEARCH, Duration.ofMinutes(15),
        Caches.GUTENBERG_FILL, Duration.ofHours(6),
        Caches.ARCHIVE_FILE, Duration.ofHours(24),
        Caches.LIVE_PODCASTS, Duration.ofMinutes(30),
        Caches.TRANSLATIONS, Duration.ofHours(24));
    ttl.forEach((name, d) -> mgr.registerCustomCache(name,
        Caffeine.newBuilder().expireAfterWrite(d).maximumSize(2_000).build()));
    return mgr;
  }
}
