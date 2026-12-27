package app.usomi.unit;

import static org.assertj.core.api.Assertions.assertThat;

import app.usomi.config.AppProperties;
import app.usomi.security.RateLimitFilter;
import java.time.Duration;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

class PureLogicTest {

  @Test
  void jwtDurationsMatchJsonwebtokenFormat() throws Exception {
    var parse = app.usomi.security.JwtService.class.getDeclaredMethod("parseDuration", String.class);
    parse.setAccessible(true);
    assertThat(parse.invoke(null, "7d")).isEqualTo(Duration.ofDays(7));
    assertThat(parse.invoke(null, "12h")).isEqualTo(Duration.ofHours(12));
    assertThat(parse.invoke(null, "3600")).isEqualTo(Duration.ofSeconds(3600));
  }

  @Test
  void databaseUrlConvertsToJdbc() throws Exception {
    var toJdbc = app.usomi.UsomiApplication.class.getDeclaredMethod("toJdbc", String.class);
    toJdbc.setAccessible(true);
    String[] r = (String[]) toJdbc.invoke(null, "postgresql://neon%40user:p%3Ass@ep-x.neon.tech:5432/usomi?sslmode=require");
    assertThat(r).containsExactly("jdbc:postgresql://ep-x.neon.tech:5432/usomi?sslmode=require", "neon@user", "p:ss");
    String[] local = (String[]) toJdbc.invoke(null, "postgres://localhost/iuea_library");
    assertThat(local[0]).isEqualTo("jdbc:postgresql://localhost/iuea_library");
  }

  @Test
  void translationChunksStayUnderLimit() throws Exception {
    var chunks = app.usomi.translate.TranslationService.class.getDeclaredMethod("chunks", String.class, int.class);
    chunks.setAccessible(true);
    String text = "Short one. " + "word ".repeat(300) + "End!";
    @SuppressWarnings("unchecked")
    var out = (java.util.List<String>) chunks.invoke(null, text, 450);
    assertThat(out).allSatisfy(c -> assertThat(c.length()).isLessThanOrEqualTo(450));
    assertThat(String.join(" ", out).replaceAll("\\s+", " ")).isEqualTo(text.replaceAll("\\s+", " ").trim());
  }

  @Test
  void seededNumMatchesJavascript() throws Exception {
    var seeded = app.usomi.podcast.PodcastService.class.getDeclaredMethod("seededNum", String.class, int.class, int.class);
    seeded.setAccessible(true);
    // Values printed by the original JS seededNum.
    assertThat(seeded.invoke(null, "Freakonomics Radio0", 3600, 600)).isEqualTo(828);
    assertThat(seeded.invoke(null, "httpsfeedsplays", 80000, 500)).isEqualTo(40897);
  }

  @Test
  void rateLimitIsPerClientAndReturns429() throws Exception {
    var filter = new RateLimitFilter(new AppProperties.RateLimit(true, 3, 60, 20));
    for (int i = 0; i < 3; i++) assertThat(call(filter, "10.0.0.1").getStatus()).isEqualTo(200);
    MockHttpServletResponse blocked = call(filter, "10.0.0.1");
    assertThat(blocked.getStatus()).isEqualTo(429);
    assertThat(blocked.getContentAsString()).contains("Too many requests");
    assertThat(call(filter, "10.0.0.2").getStatus()).isEqualTo(200);
  }

  private static MockHttpServletResponse call(RateLimitFilter f, String ip) throws Exception {
    MockHttpServletRequest req = new MockHttpServletRequest("GET", "/api/books");
    req.setRemoteAddr(ip);
    MockHttpServletResponse res = new MockHttpServletResponse();
    f.doFilter(req, res, new MockFilterChain());
    return res;
  }
}
