package app.usomi;

import java.net.URI;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.ConfigurationPropertiesScan;
import org.springframework.cache.annotation.EnableCaching;
import org.springframework.scheduling.annotation.EnableAsync;
import org.springframework.scheduling.annotation.EnableScheduling;

@SpringBootApplication
@ConfigurationPropertiesScan
@EnableCaching
@EnableScheduling
@EnableAsync
public class UsomiApplication {

  public static void main(String[] args) {
    adaptDatabaseUrl();
    SpringApplication.run(UsomiApplication.class, args);
  }

  /** Accept the same postgres://user:pass@host/db DATABASE_URL the Express server used. */
  static void adaptDatabaseUrl() {
    String raw = System.getenv("DATABASE_URL");
    if (System.getenv("JDBC_DATABASE_URL") != null || raw == null || raw.isBlank()) return;
    String[] jdbc = toJdbc(raw);
    System.setProperty("JDBC_DATABASE_URL", jdbc[0]);
    if (jdbc[1] != null && System.getenv("DB_USERNAME") == null) System.setProperty("DB_USERNAME", jdbc[1]);
    if (jdbc[2] != null && System.getenv("DB_PASSWORD") == null) System.setProperty("DB_PASSWORD", jdbc[2]);
  }

  /** Returns {jdbcUrl, user, password}. */
  static String[] toJdbc(String url) {
    if (url.startsWith("jdbc:")) return new String[] {url, null, null};
    URI u = URI.create(url.replaceFirst("^postgres(ql)?://", "http://"));
    String user = null, pass = null;
    if (u.getRawUserInfo() != null) {
      String[] parts = u.getRawUserInfo().split(":", 2);
      user = java.net.URLDecoder.decode(parts[0], java.nio.charset.StandardCharsets.UTF_8);
      if (parts.length > 1) pass = java.net.URLDecoder.decode(parts[1], java.nio.charset.StandardCharsets.UTF_8);
    }
    String port = u.getPort() > 0 ? ":" + u.getPort() : "";
    String query = u.getRawQuery() != null ? "?" + u.getRawQuery() : "";
    return new String[] {"jdbc:postgresql://" + u.getHost() + port + u.getRawPath() + query, user, pass};
  }
}
