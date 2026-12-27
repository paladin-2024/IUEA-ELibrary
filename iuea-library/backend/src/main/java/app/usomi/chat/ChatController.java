package app.usomi.chat;

import app.usomi.common.ApiException;
import app.usomi.user.User;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.StreamingResponseBody;
import tools.jackson.databind.json.JsonMapper;

@RestController
@RequestMapping("/api/chat")
public class ChatController {
  public record ChatReq(@NotBlank(message = "message is required.") String message, String language, String chapter) {}

  private final ChatService chat;
  private final JsonMapper json;

  public ChatController(ChatService chat, JsonMapper json) {
    this.chat = chat;
    this.json = json;
  }

  @PostMapping("/{bookId}")
  public Map<String, Object> send(@AuthenticationPrincipal User user, @PathVariable String bookId, @Valid @RequestBody ChatReq req) {
    String lang = req.language() == null || req.language().isBlank() ? "English" : req.language().trim();
    return Map.of("reply", chat.reply(user.id, bookId, req.message().trim(), lang, req.chapter() == null ? "" : req.chapter()));
  }

  /** Server-sent events: {@code data: {"chunk": ...}} lines, then {@code data: [DONE]}. */
  @GetMapping("/{bookId}/stream")
  public ResponseEntity<?> stream(@AuthenticationPrincipal User user, @PathVariable String bookId,
      @RequestParam(required = false) String message, @RequestParam(defaultValue = "English") String language,
      @RequestParam(defaultValue = "") String chapter) {
    if (message == null || message.isBlank()) throw ApiException.badRequest("message is required.");
    StreamingResponseBody body = out -> {
      try {
        chat.stream(user.id, bookId, message.trim(), language, chapter, chunk -> write(out, Map.of("chunk", chunk)));
        out.write("data: [DONE]\n\n".getBytes(StandardCharsets.UTF_8));
        out.flush();
      } catch (ApiException | UncheckedIOException e) {
        write(out, Map.of("error", e.getMessage() == null ? "Stream failed." : e.getMessage()));
      }
    };
    return ResponseEntity.ok()
        .contentType(MediaType.TEXT_EVENT_STREAM)
        .header(HttpHeaders.CACHE_CONTROL, "no-cache")
        .header("X-Accel-Buffering", "no")
        .body(body);
  }

  @GetMapping("/{bookId}/history")
  public Map<String, Object> history(@AuthenticationPrincipal User user, @PathVariable String bookId) {
    return Map.of("messages", chat.history(user.id, bookId));
  }

  @DeleteMapping("/{bookId}")
  public Map<String, Object> clear(@AuthenticationPrincipal User user, @PathVariable String bookId) {
    chat.clear(user.id, bookId);
    return Map.of("message", ChatService.GENERAL_BOOK_ID.equals(bookId) ? "Done." : "Chat history cleared.");
  }

  private void write(OutputStream out, Map<String, Object> payload) {
    try {
      out.write(("data: " + json.writeValueAsString(payload) + "\n\n").getBytes(StandardCharsets.UTF_8));
      out.flush();
    } catch (IOException e) {
      throw new UncheckedIOException(e);
    }
  }

  private static final class UncheckedIOException extends RuntimeException {
    UncheckedIOException(IOException e) {
      super("Client disconnected.", e);
    }
  }
}
