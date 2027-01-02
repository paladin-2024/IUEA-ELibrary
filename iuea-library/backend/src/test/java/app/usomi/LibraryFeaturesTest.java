package app.usomi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.awaitility.Awaitility.await;
import static org.hamcrest.Matchers.hasSize;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.usomi.book.Book;
import app.usomi.user.User;
import java.time.Duration;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.http.MediaType;

class LibraryFeaturesTest extends IntegrationTest {

  @Test
  void listFilterAndPaginate() throws Exception {
    book("Contract Law", "Okello", "Law");
    Book eng = book("Engineering Basics", "Kato", "Engineering");
    eng.languages = new java.util.ArrayList<>(List.of("English", "French"));
    books.save(eng);
    mvc.perform(get("/api/books").param("category", "Engineering"))
        .andExpect(status().isOk()).andExpect(jsonPath("$.books", hasSize(1)))
        .andExpect(jsonPath("$.total").value(1)).andExpect(jsonPath("$.books[0].isActive").value(true));
    mvc.perform(get("/api/books").param("language", "French"))
        .andExpect(jsonPath("$.books[0].title").value("Engineering Basics"));
    mvc.perform(get("/api/books").param("limit", "1"))
        .andExpect(jsonPath("$.books", hasSize(1))).andExpect(jsonPath("$.pages").value(2));
  }

  @Test
  void searchCombinesDatabaseAndExternal() throws Exception {
    book("Introduction to Law", "Okello", "Law");
    Mockito.when(catalog.searchAll("law")).thenReturn(List.of(
        Map.of("title", "Introduction to Law", "source", "gutenberg"),
        Map.of("title", "Law of the Sea", "source", "archive")));
    mvc.perform(get("/api/books/search").param("q", "law"))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.books", hasSize(1)))
        .andExpect(jsonPath("$.external", hasSize(1)))
        .andExpect(jsonPath("$.external[0].title").value("Law of the Sea"));
    mvc.perform(get("/api/books/search")).andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Query parameter q is required."));
  }

  @Test
  void searchTreatsWildcardsLiterally() throws Exception {
    book("100% Pure", "A", "General");
    book("Plain", "B", "General");
    mvc.perform(get("/api/books/search").param("q", "%")).andExpect(jsonPath("$.books", hasSize(1)));
  }

  @Test
  void bookByGutenbergAliasAndSimilar() throws Exception {
    Book b = book("Pride and Prejudice", "Austen", "Fiction");
    b.gutenbergId = 1342;
    books.save(b);
    book("Emma", "Austen", "Romance");
    mvc.perform(get("/api/books/g1342")).andExpect(status().isOk()).andExpect(jsonPath("$.book.id").value(b.id));
    mvc.perform(get("/api/books/" + b.id + "/similar")).andExpect(jsonPath("$.books[0].title").value("Emma"));
    mvc.perform(get("/api/books/missing")).andExpect(status().isNotFound());
  }

  @Test
  void resolveImportsOnceThenReuses() throws Exception {
    var payload = Map.of("title", "Ulysses", "author", "Joyce", "gutenbergId", 4300, "source", "gutenberg");
    String first = mvc.perform(post("/api/books/resolve").contentType(MediaType.APPLICATION_JSON).content(body(payload)))
        .andExpect(status().isOk()).andReturn().getResponse().getContentAsString();
    String second = mvc.perform(post("/api/books/resolve").contentType(MediaType.APPLICATION_JSON).content(body(payload)))
        .andReturn().getResponse().getContentAsString();
    assertThat(read(first).get("book")).extracting("id").isEqualTo(((Map<?, ?>) read(second).get("book")).get("id"));
    assertThat(books.count()).isEqualTo(1);
  }

  @Test
  void progressAcceptsIntChapterAndUpdatesStreak() throws Exception {
    User u = user("reader@example.com", "student");
    Book b = book("Torts", "Mugisha", "Law");
    mvc.perform(auth(put("/api/progress/" + b.id), u).contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("currentChapter", 3, "percentComplete", 42.5, "minutesRead", 25,
                "highlights", List.of(Map.of("text", "duty of care", "createdAt", "2026-12-01T10:00:00Z")),
                "bookmarks", List.of(5, Map.of("page", 9))))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.progress.currentChapter").value(3))
        .andExpect(jsonPath("$.progress.bookmarks[1]").value(9))
        .andExpect(jsonPath("$.progress.highlights[0].id").isString());

    await().atMost(Duration.ofSeconds(5)).untilAsserted(() -> {
      User fresh = users.findById(u.id).orElseThrow();
      assertThat(fresh.currentStreak).isEqualTo(1);
      assertThat(fresh.totalXp).isEqualTo(5);
      assertThat(fresh.totalReadingMinutes).isEqualTo(25);
    });

    mvc.perform(auth(get("/api/books/continue"), u))
        .andExpect(jsonPath("$.books[0].progress.percentComplete").value(42.5));
    mvc.perform(auth(get("/api/progress"), u)).andExpect(jsonPath("$.progress[0].book.title").value("Torts"));
    mvc.perform(auth(get("/api/streaks"), u))
        .andExpect(jsonPath("$.currentStreak").value(1)).andExpect(jsonPath("$.allBadges", hasSize(9)));

    String hlId = jdbc.queryForObject("select highlights->0->>'id' from \"UserProgress\"", String.class);
    mvc.perform(auth(get("/api/library/highlights"), u)).andExpect(jsonPath("$.highlights[0].book.title").value("Torts"));
    mvc.perform(auth(delete("/api/library/highlights/" + b.id + "/" + hlId), u)).andExpect(status().isOk());
    mvc.perform(auth(get("/api/library/highlights"), u)).andExpect(jsonPath("$.highlights", hasSize(0)));
  }

  @Test
  void completingABookEarnsFirstBookBadge() throws Exception {
    User u = user("finisher@example.com", "student");
    Book b = book("Short Story", "Anon", "Fiction");
    mvc.perform(auth(put("/api/progress/" + b.id), u).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("percentComplete", 100)))).andExpect(jsonPath("$.progress.isCompleted").value(true));
    await().atMost(Duration.ofSeconds(5)).untilAsserted(() ->
        assertThat(users.findById(u.id).orElseThrow().badges).contains("first_book", "speed_reader"));
  }

  @Test
  void shelvesAndCollections() throws Exception {
    User u = user("shelf@example.com", "student");
    Book b = book("Equity", "Nsubuga", "Law");
    mvc.perform(auth(post("/api/library/save/" + b.id), u)).andExpect(status().isOk());
    mvc.perform(auth(get("/api/library/saved"), u)).andExpect(jsonPath("$.books[0].title").value("Equity"));
    mvc.perform(auth(delete("/api/library/save/" + b.id), u)).andExpect(status().isOk());
    mvc.perform(auth(get("/api/library/saved"), u)).andExpect(jsonPath("$.books", hasSize(0)));

    mvc.perform(auth(post("/api/library/downloads/" + b.id), u)).andExpect(status().isOk());
    mvc.perform(auth(get("/api/library/downloads"), u)).andExpect(jsonPath("$.downloads[0].id").value(b.id));

    String created = mvc.perform(auth(post("/api/library/collections"), u).contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("name", "Exam prep")))).andExpect(status().isCreated())
        .andReturn().getResponse().getContentAsString();
    String colId = ((Map<?, ?>) read(created).get("collection")).get("id").toString();
    mvc.perform(auth(post("/api/library/collections/" + colId + "/books"), u).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("bookId", b.id)))).andExpect(status().isOk());
    mvc.perform(auth(get("/api/library/collections"), u)).andExpect(jsonPath("$.collections[0].bookIds[0]").value(b.id));

    User other = user("other@example.com", "student");
    mvc.perform(auth(delete("/api/library/collections/" + colId), other)).andExpect(status().isNotFound());
    mvc.perform(auth(post("/api/library/save/not-a-book"), u)).andExpect(status().isNotFound());
  }

  @Test
  void reviewsRecalculateRatingAndSortByHelpful() throws Exception {
    Book b = book("Criminal Law", "Kizza", "Law");
    User a = user("a@example.com", "student");
    User c = user("c@example.com", "student");
    mvc.perform(auth(post("/api/reviews/" + b.id), a).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("rating", 5, "text", "Great")))).andExpect(status().isCreated());
    String r2 = mvc.perform(auth(post("/api/reviews/" + b.id), c).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("rating", 2)))).andReturn().getResponse().getContentAsString();
    assertThat(books.findById(b.id).orElseThrow().rating).isEqualTo(3.5);

    String r2Id = ((Map<?, ?>) read(r2).get("review")).get("id").toString();
    mvc.perform(auth(post("/api/reviews/" + b.id + "/helpful"), a).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("reviewId", r2Id)))).andExpect(jsonPath("$.voted").value(true));
    mvc.perform(auth(get("/api/reviews/" + b.id).param("sort", "helpful"), a))
        .andExpect(jsonPath("$.reviews[0].id").value(r2Id))
        .andExpect(jsonPath("$.reviews[0].votedHelpful").value(true))
        .andExpect(jsonPath("$.reviews[0].user.name").value("Test student"))
        .andExpect(jsonPath("$.ratingBreakdown.5").value(1))
        .andExpect(jsonPath("$.total").value(2));

    mvc.perform(auth(post("/api/reviews/" + b.id), a).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("rating", 9)))).andExpect(status().isBadRequest());
    mvc.perform(auth(delete("/api/reviews/" + b.id), a)).andExpect(status().isOk());
    assertThat(books.findById(b.id).orElseThrow().rating).isEqualTo(2.0);
  }

  @Test
  void borrowLifecycle() throws Exception {
    Book b = book("Land Law", "Ssempebwa", "Law");
    User s = user("borrower@example.com", "student");
    User admin = user("librarian@example.com", "admin");
    String req = mvc.perform(auth(post("/api/borrowing"), s).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("bookId", b.id)))).andExpect(status().isCreated()).andReturn().getResponse().getContentAsString();
    String loanId = ((Map<?, ?>) read(req).get("request")).get("id").toString();
    mvc.perform(auth(post("/api/borrowing"), s).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("bookId", b.id)))).andExpect(status().isConflict());

    mvc.perform(auth(patch("/api/borrowing/" + loanId), admin).contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("status", "approved", "shelfLocation", "B-12", "loanDays", 7))))
        .andExpect(status().isOk()).andExpect(jsonPath("$.loan.status").value("approved"))
        .andExpect(jsonPath("$.loan.dueDate").isString());
    mvc.perform(auth(patch("/api/borrowing/" + loanId), admin).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("status", "active")))).andExpect(status().isOk());

    jdbc.update("update \"BorrowRequest\" set \"dueDate\" = now() - interval '1 day' where id = ?", loanId);
    mvc.perform(auth(get("/api/borrowing/my"), s)).andExpect(jsonPath("$.loans[0].status").value("overdue"));

    mvc.perform(auth(post("/api/borrowing/" + loanId + "/renew"), s)).andExpect(status().isOk());
    mvc.perform(auth(patch("/api/borrowing/" + loanId), admin).contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("status", "returned"))))
        .andExpect(jsonPath("$.loan.status").value("active")).andExpect(jsonPath("$.loan.renewalCount").value(1));
    mvc.perform(auth(get("/api/borrowing"), admin))
        .andExpect(jsonPath("$.loans[0].user.email").value("borrower@example.com"));
    mvc.perform(auth(get("/api/borrowing/stats"), admin)).andExpect(jsonPath("$.stats.active").value(1));
  }

  @Test
  void adminBookEditKeepsUnsentFields() throws Exception {
    User admin = user("admin@example.com", "admin");
    Book b = book("Old title", "X", "Law");
    mvc.perform(auth(patch("/api/admin/books/" + b.id), admin).contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("title", "New title"))))
        .andExpect(status().isOk()).andExpect(jsonPath("$.book.title").value("New title"))
        .andExpect(jsonPath("$.book.faculty[0]").value("Law"))
        .andExpect(jsonPath("$.book.tags[0]").value("intro"));
    mvc.perform(auth(patch("/api/admin/books/" + b.id + "/toggle"), admin)).andExpect(jsonPath("$.book.isActive").value(false));
    mvc.perform(get("/api/books")).andExpect(jsonPath("$.total").value(0));
  }

  @Test
  void adminAnalyticsQueriesRun() throws Exception {
    User admin = user("analyst@example.com", "admin");
    Book b = book("Data", "Y", "Science");
    mvc.perform(auth(put("/api/progress/" + b.id), admin).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("percentComplete", 10)))).andExpect(status().isOk());
    mvc.perform(auth(get("/api/admin/analytics"), admin))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.topBooks[0].bookId").value(b.id))
        .andExpect(jsonPath("$.langDist[0].name").value("English"))
        .andExpect(jsonPath("$.dailyReads[0].count").value(1))
        .andExpect(jsonPath("$.hourlyActivity", hasSize(1)));
    mvc.perform(auth(get("/api/admin/stats"), admin)).andExpect(jsonPath("$.dailyReaders[0].count").value(1));
    mvc.perform(auth(get("/api/admin/users").param("q", "analyst"), admin)).andExpect(jsonPath("$.users", hasSize(1)));
  }

  @Test
  void adminCannotDeleteThemselvesButCanDeleteOthers() throws Exception {
    User admin = user("boss@example.com", "admin");
    User victim = user("leaver@example.com", "student");
    Book b = book("Any", "Z", "Law");
    mvc.perform(auth(post("/api/library/save/" + b.id), victim)).andExpect(status().isOk());
    mvc.perform(auth(delete("/api/admin/users/" + admin.id), admin)).andExpect(status().isBadRequest());
    mvc.perform(auth(delete("/api/admin/users/" + victim.id), admin)).andExpect(status().isOk());
    assertThat(users.existsById(victim.id)).isFalse();
    mvc.perform(auth(patch("/api/admin/users/" + admin.id + "/role"), admin).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("role", "wizard")))).andExpect(status().isBadRequest());
  }

  @Test
  void podcastsMergeDatabaseAndLiveAndHideSubscribers() throws Exception {
    User u = user("listener@example.com", "student");
    jdbc.update("insert into \"Podcast\" (id, title, \"rssUrl\", category, subscribers, \"updatedAt\") "
        + "values ('p1', 'Campus Talks', 'https://x/rss', 'Education', '{}', now())");
    Mockito.when(podcastService.live(Mockito.anyString(), Mockito.anyString())).thenReturn(new app.usomi.podcast.PodcastService.Live(
        List.of(Map.of("id", "ep1", "title", "Live Episode")), List.of("All", "Education")));
    mvc.perform(get("/api/podcasts"))
        .andExpect(jsonPath("$.podcasts", hasSize(2)))
        .andExpect(jsonPath("$.podcasts[0].author").value(""))
        .andExpect(jsonPath("$.categories[1]").value("Education"));
    mvc.perform(auth(post("/api/podcasts/subscribe/p1"), u)).andExpect(jsonPath("$.subscriberCount").value(1));
    mvc.perform(auth(get("/api/podcasts/subscriptions"), u))
        .andExpect(jsonPath("$.podcasts[0].id").value("p1"))
        .andExpect(jsonPath("$.podcasts[0].subscribers").doesNotExist());
    mvc.perform(post("/api/podcasts/p1/play")).andExpect(jsonPath("$.playCount").value(1));
  }

  @Test
  void chatKeepsHistoryPerBook() throws Exception {
    User u = user("chatter@example.com", "student");
    Book b = book("Jurisprudence", "Hart", "Law");
    Mockito.when(gemini.reply(Mockito.anyList(), Mockito.anyString())).thenReturn("Law is a system of rules.");
    mvc.perform(auth(post("/api/chat/" + b.id), u).contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("message", "What is law?"))))
        .andExpect(jsonPath("$.reply").value("Law is a system of rules."));
    mvc.perform(auth(get("/api/chat/" + b.id + "/history"), u)).andExpect(jsonPath("$.messages", hasSize(2)))
        .andExpect(jsonPath("$.messages[1].role").value("assistant"));
    mvc.perform(auth(post("/api/chat/__general__"), u).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("message", "hi")))).andExpect(status().isOk());
    mvc.perform(auth(delete("/api/chat/" + b.id), u)).andExpect(status().isOk());
    mvc.perform(auth(get("/api/chat/" + b.id + "/history"), u)).andExpect(jsonPath("$.messages", hasSize(0)));
  }

  @Test
  void upstreamOutageIsBadGatewayNotServerError() throws Exception {
    User admin = user("ops@example.com", "admin");
    Mockito.when(catalog.searchGutenberg("law")).thenThrow(new org.springframework.web.client.ResourceAccessException("timeout"));
    mvc.perform(auth(get("/api/admin/books/discover").param("q", "law"), admin))
        .andExpect(status().isBadGateway())
        .andExpect(jsonPath("$.message").value("An external service did not respond. Please try again shortly."));
  }

  @Test
  void storedPodcastsDoNotWaitForSlowDiscovery() throws Exception {
    jdbc.update("insert into \"Podcast\" (id, title, \"rssUrl\", subscribers, \"updatedAt\") values ('p1', 'Campus Talks', 'https://x/rss', '{}', now())");
    Mockito.when(podcastService.live(Mockito.anyString(), Mockito.anyString())).thenAnswer(i -> {
      Thread.sleep(6000);
      return new app.usomi.podcast.PodcastService.Live(List.of(), List.of("All"));
    });
    long start = System.nanoTime();
    mvc.perform(get("/api/podcasts")).andExpect(jsonPath("$.podcasts[0].title").value("Campus Talks"));
    assertThat(Duration.ofNanos(System.nanoTime() - start)).isLessThan(Duration.ofSeconds(4));
  }

  @Test
  void newBookAlertsReachReadersOfTheTopicOnly() throws Exception {
    User reader = user("law-reader@example.com", "student");
    user("no-books@example.com", "student");
    Book b = book("Torts", "Ann Author", "Law");
    mvc.perform(auth(put("/api/progress/" + b.id), reader).contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("percentComplete", 5)))).andExpect(status().isOk());
    assertThat(users.findReadersOf("Law")).extracting(u -> u.email).containsExactly("law-reader@example.com");
    assertThat(users.findReadersOf("Science")).isEmpty();
  }

  @Test
  void openingACatalogueBookAddsItWithOurDetailsNotTheCallers() throws Exception {
    Mockito.when(catalog.gutenbergBook(1661)).thenReturn(Map.of("gutenbergId", 1661, "title", "The Adventures of Sherlock Holmes",
        "author", "Arthur Conan Doyle", "category", "Fiction", "fileUrl", "https://www.gutenberg.org/ebooks/1661.epub3.images", "fileFormat", "epub"));
    mvc.perform(post("/api/books/resolve").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("title", "Fake", "gutenbergId", 1661, "fileUrl", "https://evil.example/x.epub"))))
        .andExpect(jsonPath("$.book.title").value("The Adventures of Sherlock Holmes"))
        .andExpect(jsonPath("$.book.fileUrl").value("https://www.gutenberg.org/ebooks/1661.epub3.images"));
    mvc.perform(get("/api/books/g1661")).andExpect(jsonPath("$.book.author").value("Arthur Conan Doyle"));
    mvc.perform(get("/api/books/g999")).andExpect(status().isNotFound());
    assertThat(books.count()).isEqualTo(1);
  }

  @Test
  void outsideResultsRespectTopicAndLanguage() throws Exception {
    Mockito.when(catalog.searchAll("war")).thenReturn(List.of(
        Map.of("title", "War and Peace", "category", "Fiction", "languages", List.of("English")),
        Map.of("title", "Guerre et paix", "category", "Fiction", "languages", List.of("French")),
        Map.of("title", "On War", "category", "History", "languages", List.of("English"))));
    mvc.perform(get("/api/books/search").param("q", "war").param("category", "Fiction").param("language", "English"))
        .andExpect(jsonPath("$.external", hasSize(1))).andExpect(jsonPath("$.external[0].title").value("War and Peace"));
  }

  @Test
  void yesterdaysReadersStayInTheChart() throws Exception {
    User u = user("daily@example.com", "student");
    User admin = user("stats@example.com", "admin");
    Book b = book("Torts", "Ann Author", "Law");
    jdbc.update("insert into \"ReadingLog\" values (?, ?, date_trunc('hour', now() at time zone 'UTC' - interval '1 day'))", u.id, b.id);
    for (int i = 0; i < 2; i++) {
      mvc.perform(auth(put("/api/progress/" + b.id), u).contentType(MediaType.APPLICATION_JSON)
          .content(body(Map.of("percentComplete", 5)))).andExpect(status().isOk());
    }
    mvc.perform(auth(get("/api/admin/stats"), admin)).andExpect(jsonPath("$.dailyReaders", hasSize(2)))
        .andExpect(jsonPath("$.dailyReaders[1].count").value(1));
    mvc.perform(auth(get("/api/admin/status"), admin)).andExpect(jsonPath("$.notifications").value(false)).andExpect(jsonPath("$.podcastIndex").value(false));
    mvc.perform(auth(get("/api/admin/status"), u)).andExpect(status().isForbidden());
  }

  @Test
  void followingAnOnlineShowStoresIt() throws Exception {
    User u = user("fan@example.com", "student");
    Mockito.when(podcastService.adopt("itunes42")).thenAnswer(i -> {
      jdbc.update("insert into \"Podcast\" (id, title, \"rssUrl\", subscribers, \"updatedAt\") values ('itunes42', 'Radiolab', 'https://r/rss', '{}', now())");
      var p = new app.usomi.podcast.Podcast();
      p.id = "itunes42";
      p.title = "Radiolab";
      p.rssUrl = "https://r/rss";
      return p;
    });
    mvc.perform(auth(post("/api/podcasts/subscribe/itunes42"), u)).andExpect(jsonPath("$.subscriberCount").value(1));
    mvc.perform(auth(get("/api/podcasts/subscriptions"), u)).andExpect(jsonPath("$.podcasts[0].id").value("itunes42"));
    mvc.perform(auth(post("/api/podcasts/subscribe/nope"), u)).andExpect(status().isNotFound());
  }

  @Test
  void podcastOutageIsNotReportedAsNoResults() throws Exception {
    Mockito.when(podcastService.find("radiolab", "All")).thenThrow(new org.springframework.web.client.ResourceAccessException("timed out"));
    mvc.perform(auth(get("/api/admin/podcasts/discover").param("q", "radiolab"), user("boss@example.com", "admin")))
        .andExpect(status().isBadGateway());
  }

  @Test
  void anyoneCanReadABookFileButOnlyFromTheLibrariesWeTrust() throws Exception {
    Book uploaded = book("Uploaded", "Someone", "Fiction");
    uploaded.fileFormat = "epub";
    uploaded.fileKey = "books/web-reader-test.epub";
    books.save(uploaded);
    java.nio.file.Path file = java.nio.file.Path.of("target/test-uploads", uploaded.fileKey);
    java.nio.file.Files.createDirectories(file.getParent());
    java.nio.file.Files.writeString(file, "PK book");
    mvc.perform(get("/api/books/" + uploaded.id + "/file")).andExpect(status().isOk())
        .andExpect(content().contentType("application/epub+zip")).andExpect(content().string("PK book"));

    Book elsewhere = book("Elsewhere", "Someone", "Fiction");
    elsewhere.fileFormat = "epub";
    for (String url : List.of("http://169.254.169.254/latest/meta-data", "https://gutenberg.org.example.com/1.epub", "http://www.gutenberg.org/1.epub")) {
      elsewhere.fileUrl = url;
      books.save(elsewhere);
      mvc.perform(get("/api/books/" + elsewhere.id + "/file")).andExpect(status().isNotFound());
    }
  }
}
