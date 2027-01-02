package app.usomi.config;

import java.util.Arrays;
import java.util.List;
import org.springframework.boot.context.properties.ConfigurationProperties;

@ConfigurationProperties("usomi")
public record AppProperties(
    String env,
    String jwtSecret,
    String jwtExpiresIn,
    String googleClientIds,
    String geminiApiKey,
    String geminiModel,
    String adminEmail,
    String mailFrom,
    String webUrl,
    String serverUrl,
    String corsOrigins,
    String mymemoryEmail,
    String uploadsDir,
    String standardEbooksEmail,
    PodcastIndex podcastIndex,
    R2 r2,
    Firebase firebase,
    RateLimit rateLimit,
    Jobs jobs) {

  public record R2(String accountId, String accessKey, String secretKey, String bucket, String publicUrl) {
    public boolean configured() {
      return notBlank(bucket) && notBlank(accountId) && notBlank(accessKey);
    }
  }

  public record PodcastIndex(String key, String secret) {
    public boolean configured() {
      return notBlank(key) && notBlank(secret);
    }
  }

  public record Firebase(String projectId, String clientEmail, String privateKey) {
    public boolean configured() {
      return notBlank(projectId) && notBlank(clientEmail) && notBlank(privateKey);
    }
  }

  public record RateLimit(boolean enabled, int defaultPer15min, int authPer15min, int chatPerMin) {}

  public record Jobs(boolean enabled) {}

  public boolean isProduction() {
    return "production".equalsIgnoreCase(env);
  }

  public List<String> googleAudiences() {
    return split(googleClientIds);
  }

  public List<String> corsOriginList() {
    return split(corsOrigins);
  }

  private static List<String> split(String csv) {
    if (csv == null) return List.of();
    return Arrays.stream(csv.split(",")).map(String::trim).filter(s -> !s.isEmpty()).toList();
  }

  static boolean notBlank(String s) {
    return s != null && !s.isBlank();
  }
}
