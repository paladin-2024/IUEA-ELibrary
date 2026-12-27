package app.usomi.security;

import app.usomi.config.AppProperties;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.LinkedHashMap;
import java.util.Map;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

/**
 * Minimal HS256 JWT, byte-compatible with the {@code jsonwebtoken} package the Express server used
 * (payload {@code {id, role, iat, exp}}, secret used as raw UTF-8 bytes of any length).
 */
@Service
public class JwtService {
  private static final Base64.Encoder ENC = Base64.getUrlEncoder().withoutPadding();
  private static final Base64.Decoder DEC = Base64.getUrlDecoder();
  private static final byte[] HEADER = "{\"alg\":\"HS256\",\"typ\":\"JWT\"}".getBytes(StandardCharsets.UTF_8);

  private final byte[] secret;
  private final Duration ttl;
  private final JsonMapper json;

  public JwtService(AppProperties props, JsonMapper json) {
    this.secret = props.jwtSecret().getBytes(StandardCharsets.UTF_8);
    this.ttl = parseDuration(props.jwtExpiresIn());
    this.json = json;
  }

  public record Claims(String id, String role) {}

  public String sign(String userId, String role) {
    long now = Instant.now().getEpochSecond();
    Map<String, Object> payload = new LinkedHashMap<>();
    payload.put("id", userId);
    payload.put("role", role);
    payload.put("iat", now);
    payload.put("exp", now + ttl.toSeconds());
    String head = ENC.encodeToString(HEADER) + "." + ENC.encodeToString(json.writeValueAsBytes(payload));
    return head + "." + ENC.encodeToString(hmac(head));
  }

  /** @return the claims, or {@code null} when the token is malformed, forged or expired. */
  public Claims verify(String token) {
    try {
      String[] parts = token.split("\\.");
      if (parts.length != 3) return null;
      Map<?, ?> header = json.readValue(DEC.decode(parts[0]), Map.class);
      if (!"HS256".equals(header.get("alg"))) return null;
      byte[] expected = hmac(parts[0] + "." + parts[1]);
      if (!MessageDigest.isEqual(expected, DEC.decode(parts[2]))) return null;
      Map<?, ?> payload = json.readValue(DEC.decode(parts[1]), Map.class);
      Object exp = payload.get("exp");
      if (exp instanceof Number n && n.longValue() < Instant.now().getEpochSecond()) return null;
      Object id = payload.get("id");
      if (id == null) return null;
      return new Claims(id.toString(), payload.get("role") == null ? null : payload.get("role").toString());
    } catch (RuntimeException e) {
      return null;
    }
  }

  private byte[] hmac(String data) {
    try {
      Mac mac = Mac.getInstance("HmacSHA256");
      mac.init(new SecretKeySpec(secret, "HmacSHA256"));
      return mac.doFinal(data.getBytes(StandardCharsets.UTF_8));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }

  /** Parses the jsonwebtoken/ms style values: "7d", "12h", "30m", "45s" or plain seconds. */
  static Duration parseDuration(String v) {
    if (v == null || v.isBlank()) return Duration.ofDays(7);
    String s = v.trim().toLowerCase();
    char unit = s.charAt(s.length() - 1);
    if (Character.isDigit(unit)) return Duration.ofSeconds(Long.parseLong(s));
    long n = Long.parseLong(s.substring(0, s.length() - 1).trim());
    return switch (unit) {
      case 's' -> Duration.ofSeconds(n);
      case 'm' -> Duration.ofMinutes(n);
      case 'h' -> Duration.ofHours(n);
      case 'd' -> Duration.ofDays(n);
      case 'w' -> Duration.ofDays(7 * n);
      case 'y' -> Duration.ofDays(365 * n);
      default -> Duration.ofDays(7);
    };
  }
}
