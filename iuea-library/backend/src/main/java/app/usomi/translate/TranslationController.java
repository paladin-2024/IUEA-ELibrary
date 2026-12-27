package app.usomi.translate;

import app.usomi.common.ApiException;
import app.usomi.common.Strings;
import java.util.Map;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TranslationController {
  private final TranslationService service;

  public TranslationController(TranslationService service) {
    this.service = service;
  }

  @PostMapping("/api/translate")
  public Map<String, Object> translate(@RequestBody Map<String, Object> body) {
    String text = Strings.str(body.get("text"));
    String target = Strings.str(body.get("targetLanguage"));
    if (Strings.blank(text) || Strings.blank(target)) throw ApiException.badRequest("text and targetLanguage are required.");
    String src = TranslationService.code(Strings.orDefault(Strings.str(body.get("sourceLanguage")), "en"));
    String tgt = TranslationService.code(target);
    String translated = src.equals(tgt) ? text : service.translate(text, src, tgt);
    return Map.of("translatedText", translated, "sourceLang", src, "targetLang", tgt);
  }
}
