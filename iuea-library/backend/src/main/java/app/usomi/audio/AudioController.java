package app.usomi.audio;

import app.usomi.book.Book;
import app.usomi.book.BookRepository;
import app.usomi.chat.GeminiClient;
import app.usomi.common.ApiException;
import app.usomi.common.Strings;
import app.usomi.config.AppProperties;
import app.usomi.storage.StorageService;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientResponseException;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/audio")
public class AudioController {
  private final BookRepository books;
  private final GeminiClient gemini;
  private final AudioCacheRepository cache;
  private final StorageService storage;
  private final RestClient http;
  private final AppProperties props;

  public AudioController(BookRepository books, GeminiClient gemini, AudioCacheRepository cache, StorageService storage,
      RestClient http, AppProperties props) {
    this.books = books;
    this.gemini = gemini;
    this.cache = cache;
    this.storage = storage;
    this.http = http;
    this.props = props;
  }

  /** Gemini-written spoken introduction to a book. */
  @GetMapping("/narrate/{bookId}")
  public Map<String, Object> narrate(@PathVariable String bookId) {
    Book book = books.findById(bookId).orElseThrow(() -> ApiException.notFound("Book not found."));
    StringBuilder prompt = new StringBuilder("""
        You are a university library audio narrator. Generate a rich, engaging spoken-word narration for the following \
        book that a student would hear when they open the audio player. The narration should: introduce the book and \
        author, explain what the book is about in detail, highlight key themes or topics, mention why it is relevant for \
        students, and end with an invitation to explore the book further. Write between 400 and 600 words. Write only \
        the narration text — no headings, labels, or markdown.

        """);
    prompt.append("Title: ").append(book.title).append("\nAuthor: ").append(book.author);
    if (book.publishedYear != null) prompt.append("\nYear: ").append(book.publishedYear);
    if (book.category != null) prompt.append("\nCategory: ").append(book.category);
    if (!Strings.blank(book.description)) {
      String d = book.description.trim();
      prompt.append("\n\nBook description: ").append(d, 0, Math.min(1500, d.length()));
    }
    if (book.tags != null && !book.tags.isEmpty()) {
      prompt.append("\nKey topics: ").append(String.join(", ", book.tags.subList(0, Math.min(10, book.tags.size())))).append('.');
    }
    String narration = gemini.reply(List.of(new GeminiClient.Msg("user", prompt.toString())),
        "You are Usomi's audio narrator. Respond only in English.");
    return Map.of("narration", narration.trim());
  }

  /** Google Cloud TTS → R2, cached by (text, language, voice) hash for 30 days. */
  @PostMapping("/generate")
  public ResponseEntity<Map<String, Object>> generate(@RequestBody Map<String, Object> body) {
    String text = Strings.str(body.get("text"));
    String language = Strings.orDefault(Strings.str(body.get("language")), "en");
    String voice = Strings.orDefault(Strings.str(body.get("voice")), "");
    if (Strings.blank(text)) throw ApiException.badRequest("Text is required.");
    if (text.length() > 5000) throw ApiException.badRequest("Text too long (max 5000 chars).");

    String hash = sha256(text + "|" + language + "|" + voice);
    var hit = cache.findFirstByTextHash(hash);
    if (hit.isPresent() && hit.get().fileKey != null
        && (hit.get().expiresAt == null || hit.get().expiresAt.isAfter(Instant.now()))) {
      return ResponseEntity.ok(Map.of("audioUrl", storage.signedUrl(hit.get().fileKey), "cached", true));
    }

    Map<String, Object> voiceCfg = new LinkedHashMap<>();
    voiceCfg.put("languageCode", language);
    voiceCfg.put("ssmlGender", "NEUTRAL");
    if (!voice.isEmpty()) voiceCfg.put("name", voice);
    JsonNode res;
    try {
      res = http.post().uri("https://texttospeech.googleapis.com/v1/text:synthesize?key={k}", props.geminiApiKey())
          .body(Map.of("input", Map.of("text", text), "voice", voiceCfg,
              "audioConfig", Map.of("audioEncoding", "MP3", "speakingRate", 1.0)))
          .retrieve().body(JsonNode.class);
    } catch (RestClientResponseException e) {
      return ResponseEntity.status(HttpStatus.BAD_GATEWAY)
          .body(Map.of("message", "TTS service error.", "detail", e.getResponseBodyAsString()));
    }
    byte[] mp3 = Base64.getDecoder().decode(res.path("audioContent").asString(""));
    String key = "audio/" + hash + ".mp3";
    String publicUrl = storage.upload(mp3, key, "audio/mpeg");

    AudioCache row = hit.orElseGet(AudioCache::new);
    row.textHash = hash;
    row.language = language;
    row.voiceLang = voice;
    row.fileKey = key;
    row.audioUrl = publicUrl;
    row.expiresAt = Instant.now().plus(Duration.ofDays(30));
    cache.save(row);
    return ResponseEntity.ok(Map.of("audioUrl", storage.signedUrl(key), "cached", false));
  }

  private static String sha256(String s) {
    try {
      return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(s.getBytes(StandardCharsets.UTF_8)));
    } catch (Exception e) {
      throw new IllegalStateException(e);
    }
  }
}
