package app.usomi.podcast;

import app.usomi.common.ApiException;
import app.usomi.common.Pages;
import app.usomi.user.User;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import org.springframework.data.domain.PageRequest;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/podcasts")
public class PodcastController {
  private static final Map<String, String> CATEGORY_TERMS = Map.of(
      "Technology", "technology education", "Science", "science education", "Business", "business economics",
      "History", "history africa", "Literature", "literature books", "Philosophy", "philosophy",
      "Psychology", "psychology", "Mathematics", "mathematics", "Education", "education academic");

  private final PodcastRepository podcasts;
  private final PodcastService service;

  public PodcastController(PodcastRepository podcasts, PodcastService service) {
    this.podcasts = podcasts;
    this.service = service;
  }

  @GetMapping
  @Transactional(readOnly = true)
  public Map<String, Object> list(@RequestParam(required = false) String category, @RequestParam(required = false) String language,
      @RequestParam(required = false) String q, @RequestParam(required = false) String page,
      @RequestParam(required = false) String limit) {
    Pages p = Pages.of(page, limit, 30, 100);
    String cat = category == null || "All".equals(category) ? "" : category;
    List<Podcast> db = podcasts.listActive(cat, language == null ? "" : language, PageRequest.of(p.page() - 1, p.limit()));

    String term = q != null && !q.isBlank() ? q
        : !cat.isEmpty() ? CATEGORY_TERMS.getOrDefault(cat, cat) : "education academic university";
    // Stored shows must not wait on iTunes: after 2s answer without it; the fetch still fills the cache.
    PodcastService.Live live = CompletableFuture
        .supplyAsync(() -> service.live(term, category == null ? "All" : category))
        .completeOnTimeout(new PodcastService.Live(List.of(), List.of("All")), 2, TimeUnit.SECONDS)
        .join();

    Set<String> titles = new HashSet<>();
    List<Object> merged = new ArrayList<>();
    for (Podcast pod : db) {
      merged.add(toResponse(pod, true));
      if (pod.title != null) titles.add(pod.title.toLowerCase());
    }
    for (Map<String, Object> ep : live.episodes()) {
      Object t = ep.get("title");
      if (t == null || !titles.contains(t.toString().toLowerCase())) merged.add(ep);
    }
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("podcasts", merged);
    body.put("total", merged.size());
    body.put("categories", live.categories());
    body.put("page", p.page());
    body.put("pages", 1);
    return body;
  }

  @GetMapping("/category/{cat}")
  @Transactional(readOnly = true)
  public Map<String, Object> byCategory(@PathVariable String cat) {
    return Map.of("podcasts", podcasts.findByCategoryAndIsActiveTrueOrderBySubscriberCountDesc(cat).stream()
        .map(p -> toResponse(p, false)).toList());
  }

  @GetMapping("/subscriptions")
  @Transactional(readOnly = true)
  public Map<String, Object> subscriptions(@AuthenticationPrincipal User user) {
    return Map.of("podcasts", podcasts.findSubscribed(user.id).stream().map(p -> toResponse(p, true)).toList());
  }

  @PostMapping("/subscribe/{id}")
  @Transactional
  public Map<String, Object> subscribe(@AuthenticationPrincipal User user, @PathVariable String id) {
    Podcast p = podcasts.findById(id).orElseThrow(() -> ApiException.notFound("Podcast not found."));
    if (!p.subscribers.contains(user.id)) {
      p.subscribers = new ArrayList<>(p.subscribers);
      p.subscribers.add(user.id);
    }
    p.subscriberCount = p.subscribers.size();
    podcasts.save(p);
    return Map.of("subscribed", true, "subscriberCount", p.subscriberCount);
  }

  @DeleteMapping("/subscribe/{id}")
  @Transactional
  public Map<String, Object> unsubscribe(@AuthenticationPrincipal User user, @PathVariable String id) {
    Podcast p = podcasts.findById(id).orElseThrow(() -> ApiException.notFound("Podcast not found."));
    p.subscribers = new ArrayList<>(p.subscribers.stream().filter(s -> !s.equals(user.id)).toList());
    p.subscriberCount = p.subscribers.size();
    podcasts.save(p);
    return Map.of("subscribed", false, "subscriberCount", p.subscriberCount);
  }

  @PostMapping("/{id}/play")
  @Transactional
  public Map<String, Object> play(@PathVariable String id) {
    if (podcasts.incrementPlays(id) == 0) throw ApiException.notFound("Podcast not found.");
    return Map.of("playCount", podcasts.findById(id).map(p -> p.playCount).orElse(0));
  }

  @GetMapping("/{id}")
  @Transactional(readOnly = true)
  public Map<String, Object> get(@PathVariable String id) {
    Podcast p = podcasts.findById(id).orElseThrow(() -> ApiException.notFound("Podcast not found."));
    return Map.of("podcast", toResponse(p, true));
  }

  /** Entity + {@code author} alias. Subscriber ids are never exposed to other users. */
  static Map<String, Object> toResponse(Podcast p, boolean withEpisodes) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", p.id);
    m.put("title", p.title);
    m.put("description", p.description);
    m.put("hostName", p.hostName);
    m.put("coverUrl", p.coverUrl);
    m.put("rssUrl", p.rssUrl);
    m.put("category", p.category);
    m.put("language", p.language);
    m.put("subscriberCount", p.subscriberCount);
    m.put("playCount", p.playCount);
    if (withEpisodes) {
      m.put("episodes", p.episodes);
      m.put("lastFetched", p.lastFetched);
    }
    m.put("isActive", p.isActive);
    m.put("createdAt", p.createdAt);
    m.put("updatedAt", p.updatedAt);
    m.put("author", p.hostName == null ? "" : p.hostName);
    return m;
  }
}
