package app.usomi.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.when;

import app.usomi.IntegrationTest;
import app.usomi.book.Book;
import app.usomi.book.BookService;
import com.rometools.rome.feed.synd.SyndFeed;
import com.rometools.rome.io.SyndFeedInput;
import java.io.ByteArrayInputStream;
import java.io.StringReader;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class StandardCatalogTest extends IntegrationTest {
  private static final String SITE = "https://standardebooks.org/ebooks/";
  private static final String TIME_FILE = SITE + "h-g-wells/the-time-machine/downloads/h-g-wells_the-time-machine.epub?source=feed";

  @Autowired StandardCatalog standard;
  @Autowired GutenbergCatalog gutenberg;
  @Autowired BookService service;

  @BeforeEach
  void gutenbergHasTheTimeMachine() {
    gutenberg.load(new ByteArrayInputStream("""
        Text#,Type,Issued,Title,Language,Authors,Subjects,LoCC,Bookshelves
        35,Text,2004-10-02,The Time Machine,en,"Wells, H. G. (Herbert George), 1866-1946",Time travel,PR,Category: Novels
        99,Text,2004-10-02,The Time Machine,en,"Someone, Else",Time travel,PR,Category: Novels
        """.getBytes(StandardCharsets.UTF_8)));
  }

  @Test
  void readersGetTheBetterEditionOfAGutenbergBook() throws Exception {
    standard.load(feed(entry("h-g-wells", "the-time-machine", "The Time Machine", "H. G. Wells")), false);
    assertThat(gutenberg.byId(35)).containsEntry("fileUrl", TIME_FILE).containsEntry("description", "A short summary.")
        .containsEntry("coverUrl", SITE + "h-g-wells/the-time-machine/downloads/cover-thumbnail.jpg");
    assertThat(gutenberg.byId(99).get("fileUrl")).asString().contains("gutenberg.org");
    assertThat(gutenberg.search("time machine", 5)).extracting(b -> b.get("id")).containsExactly("g35", "g99");
  }

  @Test
  void aBookSomeoneIsReadingKeepsItsFile() throws Exception {
    Book book = new Book();
    book.title = "The Time Machine";
    book.author = "H. G. Wells";
    book.gutenbergId = 35;
    book.fileUrl = "https://www.gutenberg.org/ebooks/35.epub3.images";
    book.coverUrl = "https://www.gutenberg.org/cache/epub/35/pg35.cover.medium.jpg";
    String id = books.saveAndFlush(book).id;
    jdbc.update("insert into \"UserProgress\" (id, \"userId\", \"bookId\", \"percentComplete\", \"updatedAt\") values ('p1', ?, ?, 12, now())", user("reader@example.com", "student").id, id);

    standard.load(feed(entry("h-g-wells", "the-time-machine", "The Time Machine", "H. G. Wells")), false);
    assertThat(fileAndCover(id)).containsEntry("fileUrl", book.fileUrl);
    assertThat(fileAndCover(id).get("coverUrl")).asString().contains("standardebooks.org");

    jdbc.update("delete from \"UserProgress\" where id = 'p1'");
    standard.link();
    assertThat(fileAndCover(id)).containsEntry("fileUrl", TIME_FILE);
  }

  @Test
  @SuppressWarnings("unchecked")
  void aBookGutenbergLacksCanBeFoundAndAddedButNotWithAnotherFile() throws Exception {
    standard.load(feed(entry("edgar-rice-burroughs", "tanar-of-pellucidar", "Tanar of Pellucidar", "Edgar Rice Burroughs")), false);
    when(catalog.standardBook(anyString())).thenAnswer(c -> standard.byId(c.getArgument(0)));
    when(catalog.standardBookByFile(anyString())).thenAnswer(c -> standard.byFile(c.getArgument(0)));
    String id = "se_edgar-rice-burroughs_tanar-of-pellucidar";
    Map<String, Object> found = standard.searchOthers("tanar", 5).get(0);
    assertThat(found).containsEntry("id", id);
    Book added = (Book) service.resolve(Map.of("title", "Tanar of Pellucidar", "fileUrl", found.get("fileUrl"))).get("book");
    assertThat(added.fileUrl).isEqualTo(found.get("fileUrl"));
    assertThat(service.findAnyId(id)).get().extracting(b -> b.id).isEqualTo(added.id);
    Book other = (Book) service.resolve(Map.of("title", "Trap", "author", "X", "fileUrl", "https://evil.example/x.epub")).get("book");
    assertThat(other.fileUrl).isNull();
  }

  @Test
  void anEmptyFullListDoesNotWipeWhatWeHave() throws Exception {
    standard.load(feed(entry("a", "one", "One", "A B") + entry("a", "two", "Two", "A B")), false);
    assertThatThrownBy(() -> standard.load(feed(""), true)).isInstanceOf(IllegalStateException.class);
    assertThat(standard.size()).isEqualTo(2);
  }

  private Map<String, Object> fileAndCover(String id) {
    return jdbc.queryForMap("select \"fileUrl\", \"coverUrl\" from \"Book\" where id = ?", id);
  }

  /** Same shape as the real feed: the first plain EPUB is the one to use. */
  private static String entry(String author, String name, String title, String authorName) {
    String page = SITE + author + "/" + name, file = page + "/downloads/" + author + "_" + name;
    return """
        <entry><id>%1$s</id><title>%3$s</title><author><name>%4$s</name></author><updated>2026-12-27T04:17:31Z</updated>
        <summary type="text">A short summary.</summary><category scheme="https://standardebooks.org/vocab/subjects" term="Science Fiction"/>
        <media:thumbnail height="525" url="%1$s/downloads/cover-thumbnail.jpg" width="350"/>
        <link href="%2$s_advanced.epub?source=feed" rel="enclosure" type="application/epub+zip"/>
        <link href="%2$s.epub?source=feed" rel="enclosure" type="application/epub+zip"/>
        <link href="%2$s.kepub.epub?source=feed" rel="enclosure" type="application/kepub+zip"/></entry>""".formatted(page, file, title, authorName);
  }

  private static SyndFeed feed(String entries) throws Exception {
    return new SyndFeedInput().build(new StringReader("""
        <feed xmlns="http://www.w3.org/2005/Atom" xmlns:media="http://search.yahoo.com/mrss/"><id>x</id><title>Standard Ebooks</title>
        <updated>2026-12-27T04:19:10Z</updated>%s</feed>""".formatted(entries)));
  }
}
