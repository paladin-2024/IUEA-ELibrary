package app.usomi.podcast;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

import app.usomi.config.AppProperties;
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

  private static PodcastService service(RestClient http, FeedParser feeds, AppProperties.PodcastIndex login) {
    JsonMapper json = JsonMapper.builder().build();
    AppProperties props = mock(AppProperties.class);
    when(props.podcastIndex()).thenReturn(login);
    return new PodcastService(mock(PodcastRepository.class), feeds, http, json, new PodcastIndex(http, json, props));
  }

  @Test
  void trendingShowsJoinTheChartAndCoverForAppleWhenItIsDown() throws Exception {
    RestClient.Builder http = RestClient.builder();
    MockRestServiceServer net = MockRestServiceServer.bindTo(http).ignoreExpectOrder(true).build();
    FeedParser feeds = mock(FeedParser.class);
    when(feeds.fetch(any(), any())).thenReturn(new SyndFeedInput().build(new StringReader("""
        <rss version="2.0"><channel><title>Any</title><link>https://r</link><description>x</description>
        <item><title>One</title><enclosure url="https://r/1.mp3" type="audio/mpeg" length="1"/></item></channel></rss>""")));
    net.expect(requestTo("https://itunes.apple.com/us/rss/toppodcasts/limit=10/genre=1533/json")).andRespond(withServerError());
    net.expect(requestTo("https://api.podcastindex.org/api/1.0/podcasts/trending?max=10&lang=en&cat=Science"))
        .andExpect(header("X-Auth-Key", "key"))
        .andExpect(r -> assertThat(r.getHeaders().getFirst("Authorization"))
            .isEqualTo(PodcastIndex.sha1("keysecret" + r.getHeaders().getFirst("X-Auth-Date"))))
        .andRespond(withSuccess("""
            {"feeds":[{"title":"Rising","author":"A","url":"https://up/rss","artwork":"https://up/a.jpg","itunesId":7},
                      {"title":"Not on Apple","url":"https://no/rss","itunesId":null}]}""", MediaType.APPLICATION_JSON));

    var live = service(http.build(), feeds, new AppProperties.PodcastIndex("key", "secret")).live("", "Science");

    assertThat(live.shows()).singleElement().satisfies(s ->
        assertThat(s).containsEntry("id", "itunes7").containsEntry("title", "Rising").containsEntry("coverUrl", "https://up/a.jpg"));
    assertThat(PodcastIndex.sha1("abc")).isEqualTo("a9993e364706816aba3e25717850c26c9cd0d89d");
    net.verify();
  }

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

    var live = service(http.build(), feeds, new AppProperties.PodcastIndex("", ""))
        .live("", "Science");

    assertThat(live.shows()).hasSize(1);
    assertThat(live.shows().get(0)).containsEntry("id", "itunes1").containsEntry("category", "Science");
    assertThat((List<?>) live.shows().get(0).get("episodes")).hasSize(1);
  }
}
