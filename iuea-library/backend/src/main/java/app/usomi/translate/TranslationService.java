package app.usomi.translate;

import app.usomi.config.AppProperties;
import app.usomi.config.Caches;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

/** MyMemory translation in ≤450-char sentence chunks (port of translation.controller.js). */
@Service
public class TranslationService {
  static final Map<String, String> LANGS = Map.of(
      "English", "en", "Swahili", "sw", "French", "fr", "Arabic", "ar",
      "Luganda", "lg", "Kinyarwanda", "rw", "Somali", "so", "Amharic", "am");
  private static final Pattern SENTENCE = Pattern.compile("[^.!?\\n]+[.!?\\n]*");

  private final RestClient http;
  private final AppProperties props;

  public TranslationService(RestClient http, AppProperties props) {
    this.http = http;
    this.props = props;
  }

  public static String code(String v) {
    if (v == null || v.isBlank()) return "en";
    return LANGS.getOrDefault(v, v);
  }

  /** Same page in the same language is translated once a day, not once per reader. */
  @Cacheable(cacheNames = Caches.TRANSLATIONS, key = "#source + '|' + #target + '|' + #text.hashCode() + '|' + #text.length()")
  public String translate(String text, String source, String target) {
    List<String> out = new ArrayList<>();
    for (String chunk : chunks(text.trim(), 450)) out.add(translateChunk(chunk, source, target));
    return String.join(" ", out);
  }

  private String translateChunk(String chunk, String source, String target) {
    JsonNode json = http.get().uri(u -> {
      var b = u.scheme("https").host("api.mymemory.translated.net").path("/get")
          .queryParam("q", chunk).queryParam("langpair", source + "|" + target);
      if (props.mymemoryEmail() != null && !props.mymemoryEmail().isBlank()) b.queryParam("de", props.mymemoryEmail());
      return b.build();
    }).retrieve().body(JsonNode.class);
    if (json.path("responseStatus").asInt(0) != 200) {
      throw new app.usomi.common.ApiException(HttpStatus.BAD_GATEWAY,
          json.path("responseDetails").asString("Translation failed"));
    }
    return json.path("responseData").path("translatedText").asString(chunk);
  }

  static List<String> chunks(String text, int max) {
    List<String> chunks = new ArrayList<>();
    List<String> sentences = new ArrayList<>();
    Matcher m = SENTENCE.matcher(text);
    while (m.find()) sentences.add(m.group());
    if (sentences.isEmpty()) sentences.add(text);
    String current = "";
    for (String sentence : sentences) {
      if (sentence.length() > max) {
        if (!current.isEmpty()) {
          chunks.add(current.trim());
          current = "";
        }
        String rest = sentence;
        while (rest.length() > max) {
          int cut = rest.lastIndexOf(' ', max);
          int pos = cut > 0 ? cut : max;
          chunks.add(rest.substring(0, pos).trim());
          rest = rest.substring(pos).trim();
        }
        current = rest;
      } else if ((current + sentence).length() > max) {
        if (!current.isEmpty()) chunks.add(current.trim());
        current = sentence;
      } else {
        current += sentence;
      }
    }
    if (!current.trim().isEmpty()) chunks.add(current.trim());
    return chunks;
  }
}
