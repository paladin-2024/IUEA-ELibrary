package app.usomi.chat;

import app.usomi.common.ApiException;
import app.usomi.config.AppProperties;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.function.Consumer;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** Gemini REST client (replaces @google/generative-ai). Messages use roles user/assistant. */
@Component
public class GeminiClient {
  private static final String BASE = "https://generativelanguage.googleapis.com/v1beta/models/";

  private final AppProperties props;
  private final HttpClient http;
  private final JsonMapper json;

  public GeminiClient(AppProperties props, HttpClient http, JsonMapper json) {
    this.props = props;
    this.http = http;
    this.json = json;
  }

  public record Msg(String role, String content) {}

  public String reply(List<Msg> messages, String systemPrompt) {
    HttpResponse<String> res = send(":generateContent", messages, systemPrompt, HttpResponse.BodyHandlers.ofString());
    if (res.statusCode() >= 300) throw upstream(res.body());
    return textOf(json.readTree(res.body()));
  }

  public void stream(List<Msg> messages, String systemPrompt, Consumer<String> onChunk) {
    HttpResponse<java.io.InputStream> res =
        send(":streamGenerateContent?alt=sse&", messages, systemPrompt, HttpResponse.BodyHandlers.ofInputStream());
    try (var reader = new BufferedReader(new InputStreamReader(res.body(), StandardCharsets.UTF_8))) {
      if (res.statusCode() >= 300) {
        StringBuilder sb = new StringBuilder();
        reader.lines().forEach(sb::append);
        throw upstream(sb.toString());
      }
      String line;
      while ((line = reader.readLine()) != null) {
        if (!line.startsWith("data:")) continue;
        String text = textOf(json.readTree(line.substring(5).trim()));
        if (!text.isEmpty()) onChunk.accept(text);
      }
    } catch (java.io.IOException e) {
      throw new ApiException(HttpStatus.BAD_GATEWAY, "AI service connection failed.");
    }
  }

  private <T> HttpResponse<T> send(String op, List<Msg> messages, String systemPrompt, HttpResponse.BodyHandler<T> handler) {
    String key = props.geminiApiKey();
    if (key == null || key.isBlank()) {
      throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
          "AI Assistant is not configured yet. The administrator needs to add GEMINI_API_KEY to the server.");
    }
    List<Map<String, Object>> contents = new ArrayList<>();
    for (Msg m : messages) {
      contents.add(Map.of("role", "assistant".equals(m.role()) ? "model" : "user",
          "parts", List.of(Map.of("text", m.content()))));
    }
    Map<String, Object> body = Map.of(
        "systemInstruction", Map.of("parts", List.of(Map.of("text", systemPrompt))),
        "contents", contents);
    String sep = op.endsWith("&") ? "" : "?";
    URI uri = URI.create(BASE + props.geminiModel() + op + sep + "key=" + URLEncoder.encode(key, StandardCharsets.UTF_8));
    HttpRequest req = HttpRequest.newBuilder(uri)
        .timeout(Duration.ofSeconds(60))
        .header("Content-Type", "application/json")
        .POST(HttpRequest.BodyPublishers.ofByteArray(json.writeValueAsBytes(body)))
        .build();
    try {
      return http.send(req, handler);
    } catch (java.io.IOException e) {
      throw new ApiException(HttpStatus.BAD_GATEWAY, "AI service connection failed.");
    } catch (InterruptedException e) {
      Thread.currentThread().interrupt();
      throw new ApiException(HttpStatus.BAD_GATEWAY, "AI request interrupted.");
    }
  }

  private static String textOf(JsonNode root) {
    StringBuilder sb = new StringBuilder();
    for (JsonNode cand : root.path("candidates")) {
      for (JsonNode part : cand.path("content").path("parts")) sb.append(part.path("text").asString(""));
      break;
    }
    return sb.toString();
  }

  private ApiException upstream(String body) {
    String detail = "";
    try {
      detail = json.readTree(body).path("error").path("message").asString("");
    } catch (RuntimeException ignored) {
      // non-JSON error body
    }
    return new ApiException(HttpStatus.BAD_GATEWAY, detail.isEmpty() ? "AI service error." : "AI service error: " + detail);
  }
}
