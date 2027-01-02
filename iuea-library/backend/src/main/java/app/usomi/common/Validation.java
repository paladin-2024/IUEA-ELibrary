package app.usomi.common;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Collects field errors for map-shaped bodies; {@link #throwIfAny()} mirrors the Zod 400 shape. */
public final class Validation {
  private final Map<String, List<String>> errors = new LinkedHashMap<>();

  public Validation add(String field, String message) {
    errors.computeIfAbsent(field, k -> new ArrayList<>()).add(message);
    return this;
  }

  public boolean ok() {
    return errors.isEmpty();
  }

  public void throwIfAny() {
    if (!errors.isEmpty()) throw failed(errors);
  }

  public static ApiException failed(Map<String, ?> errors) {
    return new ApiException(HttpStatus.BAD_REQUEST, "Validation failed.", Map.of("errors", errors));
  }

  public static boolean isUrl(Object v) {
    if (!(v instanceof String s)) return false;
    try {
      var u = java.net.URI.create(s);
      return u.getScheme() != null && u.getHost() != null;
    } catch (IllegalArgumentException e) {
      return false;
    }
  }
}
