package app.usomi.podcast;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import com.rometools.rome.io.SyndFeedInput;
import java.io.StringReader;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.json.JsonMapper;

class PodcastServiceTest {
  private static final MediaType APPLE = MediaType.parseMediaType("text/javascript; charset=utf-8");

  @Test
  void readsApplesChartAndKeepsShowsWhoseFeedWorks() throws Exception {
    RestClient.Builder http = RestClient.builder();
    MockRestServiceServer apple = MockRestServiceServer.bindTo(http).build();
    FeedParser feeds = mock(FeedParser.class);
    when(feeds.fetch(eq("https://good/rss"), any())).thenReturn(new SyndFeedInput().build(new StringReader("""
        <rss version="2.0"><channel><title>Radiolab</title><link>https://r</link><description>Curious</description>
        <item><title>One</title><enclosure url="https://r/1.mp3" type="audio/mpeg" length="1"/></item></channel></rss>""")));
    when(feeds.fetch(eq("https://down/rss"), any())).thenThrow(new java.io.IOException("down"));
    apple.expect(requestTo("https://itunes.apple.com/us/rss/toppodcasts/limit=10/genre=1533/json")).andRespond(withSuccess("""
        {"feed":{"entry":[{"id":{"attributes":{"im:id":"1"}}},{"id":{"attributes":{"im:id":"2"}}}]}}""", APPLE));
    apple.expect(requestTo("https://itunes.apple.com/lookup?id=1%2C2")).andRespond(withSuccess("""
        {"results":[{"collectionId":1,"collectionName":"Radiolab","artistName":"WNYC","feedUrl":"https://good/rss"},
                    {"collectionId":2,"collectionName":"Gone","feedUrl":"https://down/rss"}]}""", APPLE));

    var live = new PodcastService(mock(PodcastRepository.class), feeds, http.build(), JsonMapper.builder().build())
        .live("", "Science");

    assertThat(live.shows()).hasSize(1);
    assertThat(live.shows().get(0)).containsEntry("id", "itunes1").containsEntry("category", "Science");
    assertThat((List<?>) live.shows().get(0).get("episodes")).hasSize(1);
  }
}
