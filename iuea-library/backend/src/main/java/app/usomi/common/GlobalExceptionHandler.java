package app.usomi.common;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.http.converter.HttpMessageNotReadableException;
import org.springframework.web.HttpRequestMethodNotSupportedException;
import org.springframework.web.bind.MethodArgumentNotValidException;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.servlet.resource.NoResourceFoundException;

@RestControllerAdvice
public class GlobalExceptionHandler {
  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(ApiException.class)
  ResponseEntity<Map<String, Object>> api(ApiException e) {
    return ResponseEntity.status(e.status()).body(e.body());
  }

  /** Same shape the Zod middleware produced: {message, errors: {field: [msg]}}. */
  @ExceptionHandler(MethodArgumentNotValidException.class)
  ResponseEntity<Map<String, Object>> invalid(MethodArgumentNotValidException e) {
    Map<String, List<String>> errors = new LinkedHashMap<>();
    e.getBindingResult().getFieldErrors().forEach(fe ->
        errors.computeIfAbsent(fe.getField(), k -> new java.util.ArrayList<>()).add(fe.getDefaultMessage()));
    e.getBindingResult().getGlobalErrors().forEach(ge ->
        errors.computeIfAbsent("_", k -> new java.util.ArrayList<>()).add(ge.getDefaultMessage()));
    return ResponseEntity.badRequest().body(Map.of("message", "Validation failed.", "errors", errors));
  }

  @ExceptionHandler(HttpMessageNotReadableException.class)
  ResponseEntity<Map<String, Object>> unreadable(HttpMessageNotReadableException e) {
    return ResponseEntity.badRequest().body(Map.of("message", "Validation failed.", "errors", Map.of()));
  }

  @ExceptionHandler(DataIntegrityViolationException.class)
  ResponseEntity<Map<String, Object>> conflict(DataIntegrityViolationException e) {
    log.warn("Integrity violation: {}", e.getMostSpecificCause().getMessage());
    return ResponseEntity.status(HttpStatus.CONFLICT).body(Map.of("message", "Resource already exists or is still referenced."));
  }

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  ResponseEntity<Map<String, Object>> tooLarge(MaxUploadSizeExceededException e) {
    return ResponseEntity.status(HttpStatus.PAYLOAD_TOO_LARGE).body(Map.of("message", "File too large."));
  }

  /** A third party (catalogue, iTunes, MyMemory…) failed or timed out: their outage, not ours. */
  @ExceptionHandler(org.springframework.web.client.RestClientException.class)
  ResponseEntity<Map<String, Object>> upstream(org.springframework.web.client.RestClientException e) {
    log.warn("Upstream call failed: {}", e.getMessage());
    return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
        .body(Map.of("message", "An external service did not respond. Please try again shortly."));
  }

  @ExceptionHandler({NoResourceFoundException.class, HttpRequestMethodNotSupportedException.class})
  ResponseEntity<Map<String, Object>> notFound(Exception e) {
    return ResponseEntity.status(HttpStatus.NOT_FOUND).body(Map.of("message", "Route not found."));
  }

  @ExceptionHandler(Exception.class)
  ResponseEntity<Map<String, Object>> fallback(Exception e) {
    log.error("Unhandled error", e);
    String msg = e.getMessage() != null ? e.getMessage() : "Internal Server Error";
    return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Map.of("message", msg));
  }
}
