package app.usomi;

import app.usomi.book.Book;
import app.usomi.book.BookRepository;
import app.usomi.chat.GeminiClient;
import app.usomi.external.CatalogClient;
import app.usomi.podcast.PodcastService;
import app.usomi.security.JwtService;
import app.usomi.user.User;
import app.usomi.user.UserRepository;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.testcontainers.service.connection.ServiceConnection;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.testcontainers.postgresql.PostgreSQLContainer;
import tools.jackson.databind.json.JsonMapper;

/**
 * Full-stack tests against a real Postgres (Flyway runs every migration). Third parties (Gemini, catalogs,
 * iTunes) are mocked; rate limiting and cron jobs are off.
 */
@SpringBootTest(properties = {
    "usomi.jwt-secret=iuea-test-secret-32chars-minimum!!",
    "usomi.rate-limit.enabled=false",
    "usomi.jobs.enabled=false",
    "usomi.uploads-dir=target/test-uploads",
})
@AutoConfigureMockMvc
public abstract class IntegrationTest {
  @ServiceConnection
  static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer("postgres:16-alpine");

  static {
    POSTGRES.start();
  }

  @Autowired protected MockMvc mvc;
  @Autowired protected JsonMapper json;
  @Autowired protected UserRepository users;
  @Autowired protected BookRepository books;
  @Autowired protected JwtService jwt;
  @Autowired protected PasswordEncoder encoder;
  @Autowired protected JdbcTemplate jdbc;

  @MockitoBean protected CatalogClient catalog;
  @MockitoBean protected GeminiClient gemini;
  @MockitoBean protected PodcastService podcastService;

  @BeforeEach
  void cleanDatabase() {
    jdbc.execute("truncate \"Review\", \"BorrowRequest\", \"Collection\", \"ChatSession\", \"UserProgress\", "
        + "\"AudioCache\", \"CatalogBook\", \"StandardBook\", \"Podcast\", \"Book\", \"User\" cascade");
    Mockito.when(catalog.searchAll(Mockito.anyString())).thenReturn(List.of());
    Mockito.when(catalog.gutenbergBook(Mockito.anyInt())).thenReturn(null);
    Mockito.when(catalog.standardBook(Mockito.any())).thenReturn(null);
    Mockito.when(catalog.standardBookByFile(Mockito.any())).thenReturn(null);
    Mockito.when(catalog.classics()).thenReturn(List.of());
    Mockito.when(podcastService.live(Mockito.anyString(), Mockito.anyString()))
        .thenReturn(new PodcastService.Live(List.of(), List.of("All")));
  }

  protected User user(String email, String role) {
    User u = new User();
    u.name = "Test " + role;
    u.email = email;
    u.passwordHash = encoder.encode("password123");
    u.emailVerified = true;
    u.role = role;
    u.faculty = "Law";
    return users.save(u);
  }

  protected String token(User u) {
    return jwt.sign(u.id, u.role);
  }

  protected Book book(String title, String author, String category) {
    Book b = new Book();
    b.title = title;
    b.author = author;
    b.category = category;
    b.faculty = new java.util.ArrayList<>(List.of("Law"));
    b.tags = new java.util.ArrayList<>(List.of("intro"));
    return books.save(b);
  }

  protected MockHttpServletRequestBuilder auth(MockHttpServletRequestBuilder req, User u) {
    return req.header("Authorization", "Bearer " + token(u));
  }

  protected String body(Object o) {
    return json.writeValueAsString(o);
  }

  @SuppressWarnings("unchecked")
  protected Map<String, Object> read(String s) {
    return json.readValue(s, Map.class);
  }
}
