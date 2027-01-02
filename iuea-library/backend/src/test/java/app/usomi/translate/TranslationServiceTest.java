package app.usomi.translate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.contains;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import app.usomi.chat.GeminiClient;
import app.usomi.config.AppProperties;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.test.web.client.match.MockRestRequestMatchers;
import org.springframework.test.web.client.response.MockRestResponseCreators;
import org.springframework.web.client.RestClient;

class TranslationServiceTest {
  private final GeminiClient gemini = mock(GeminiClient.class);
  private final AppProperties props = mock(AppProperties.class);
  private final RestClient.Builder http = RestClient.builder();
  private final MockRestServiceServer myMemory = MockRestServiceServer.bindTo(http).build();
  private final TranslationService service = new TranslationService(http.build(), props, gemini);

  @Test
  void geminiFirstThenMyMemory() {
    when(props.geminiApiKey()).thenReturn("key");
    when(gemini.reply(anyList(), contains("from English to Luganda"))).thenReturn("Gemini page\n")
        .thenThrow(new IllegalStateException("quota"));
    assertThat(service.translate("Hello.", "en", "lg")).isEqualTo("Gemini page");

    myMemory.expect(MockRestRequestMatchers.anything()).andRespond(MockRestResponseCreators.withSuccess(
        "{\"responseStatus\":200,\"responseData\":{\"translatedText\":\"Backup\"}}", MediaType.APPLICATION_JSON));
    assertThat(service.translate("Hello.", "en", "lg")).isEqualTo("Backup");
  }
}
