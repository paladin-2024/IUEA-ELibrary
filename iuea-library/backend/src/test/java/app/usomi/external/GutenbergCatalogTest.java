package app.usomi.external;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import app.usomi.IntegrationTest;
import java.io.ByteArrayInputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

class GutenbergCatalogTest extends IntegrationTest {
  private static final String HEADER = "Text#,Type,Issued,Title,Language,Authors,Subjects,LoCC,Bookshelves\n";
  // Same shape as the real file: a quoted line break, missing shelves, a sound recording.
  private static final String ROWS = """
      221,Text,1999-01-01,The Return of Sherlock Holmes,en,"Doyle, Arthur Conan, 1859-1930",Detective stories,PR,Category: Short Stories
      1661,Text,1999-03-01,The Adventures of Sherlock Holmes,en,"Doyle, Arthur Conan, 1859-1930",Detective stories,PR,Banned Books; Category: Short Stories
      900,Text,1997-04-01,"The Decline and Fall
      Volume 3",en,"Gibbon, Edward, 1737-1794",Rome,DG,
      5000,Sound,2003-01-01,Sherlock Holmes aloud,en,"Doyle, Arthur Conan, 1859-1930",,PR,
      """;

  @Autowired GutenbergCatalog gutenberg;

  @Test
  void loadsTheOfficialFileAndRanksTheRealBookFirst() {
    assertThat(load(HEADER + ROWS)).isEqualTo(3);
    List<Map<String, Object>> found = gutenberg.search("sherlock hol", 10);
    assertThat(found).extracting(b -> b.get("id")).containsExactly("g1661", "g221");
    assertThat(found.get(0)).containsEntry("author", "Arthur Conan Doyle").containsEntry("category", "Fiction")
        .containsEntry("languages", List.of("English"));
    assertThat(gutenberg.byId(900)).containsEntry("title", "The Decline and Fall: Volume 3").containsEntry("category", "General");
    assertThat(gutenberg.search("'); drop & | ! :*", 10)).isEmpty();
  }

  @Test
  void aBrokenFileDoesNotReplaceTheCatalogue() {
    load(HEADER + ROWS);
    assertThatThrownBy(() -> load(HEADER)).isInstanceOf(IllegalStateException.class);
    assertThat(gutenberg.search("holmes", 10)).hasSize(2);
  }

  @Test
  void namesLanguagesAndEditions() {
    assertThat(CatalogClient.personName("Doyle, Arthur Conan, Sir, 1859-1930")).isEqualTo("Arthur Conan Doyle");
    assertThat(CatalogClient.personName("Plato, 428? BCE-348? BCE")).isEqualTo("Plato");
    assertThat(CatalogClient.personName("Lawrence, D. H. (David Herbert), 1885-1930")).isEqualTo("D. H. Lawrence");
    assertThat(CatalogClient.personName("")).isEqualTo("Unknown");
    assertThat(CatalogClient.languageName("eng")).isEqualTo("English");
    assertThat(CatalogClient.languageName("sw")).isEqualTo("Swahili");
    assertThat(CatalogClient.dedupByTitleAndAuthor(List.of(
        Map.of("title", "Frankenstein; or, The modern Prometheus", "author", "Mary Shelley"),
        Map.of("title", "Frankenstein", "author", "Mary Wollstonecraft Shelley"),
        Map.of("title", "Frankenstein", "author", "Junji Ito")))).hasSize(2);
  }

  private int load(String csv) {
    return gutenberg.load(new ByteArrayInputStream(csv.getBytes(StandardCharsets.UTF_8)));
  }
}
