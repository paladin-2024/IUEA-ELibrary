package app.usomi.common;

import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.http.HttpStatus;

/** Thrown anywhere to produce {@code {"message": ...}} with the given status, like the Express controllers did. */
public class ApiException extends RuntimeException {
  private final HttpStatus status;
  private final Map<String, Object> extra;

  public ApiException(HttpStatus status, String message) {
    this(status, message, Map.of());
  }

  public ApiException(HttpStatus status, String message, Map<String, Object> extra) {
    super(message);
    this.status = status;
    this.extra = extra;
  }

  public HttpStatus status() {
    return status;
  }

  public Map<String, Object> body() {
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("message", getMessage());
    body.putAll(extra);
    return body;
  }

  public static ApiException notFound(String message) {
    return new ApiException(HttpStatus.NOT_FOUND, message);
  }

  public static ApiException badRequest(String message) {
    return new ApiException(HttpStatus.BAD_REQUEST, message);
  }
}
