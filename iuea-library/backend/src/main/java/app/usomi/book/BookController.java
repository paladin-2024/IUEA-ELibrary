package app.usomi.book;

import app.usomi.common.Pages;
import app.usomi.user.User;
import java.util.Map;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/books")
public class BookController {
  private final BookService service;

  public BookController(BookService service) {
    this.service = service;
  }

  @GetMapping
  Map<String, Object> list(@RequestParam(required = false) String category, @RequestParam(required = false) String language,
      @RequestParam(required = false) String faculty, @RequestParam(required = false) String sort,
      @RequestParam(required = false) String page, @RequestParam(required = false) String limit) {
    return service.list(category, language, faculty, sort, Pages.of(page, limit, 20, 100));
  }

  @GetMapping("/featured")
  Map<String, Object> featured() {
    return service.featured();
  }

  @GetMapping("/search")
  Map<String, Object> search(@RequestParam(required = false) String q, @RequestParam(required = false) String category,
      @RequestParam(required = false) String language, @RequestParam(required = false) String faculty,
      @RequestParam(required = false) String page, @RequestParam(required = false) String limit) {
    return service.search(q, category, language, faculty, Pages.of(page, limit, 60, 200));
  }

  @GetMapping("/continue")
  Map<String, Object> continueReading(@AuthenticationPrincipal User user) {
    return service.continueReading(user.id);
  }

  @PostMapping("/resolve")
  Map<String, Object> resolve(@RequestBody Map<String, Object> body) {
    return service.resolve(body);
  }

  @GetMapping("/{id}")
  Map<String, Object> get(@PathVariable String id) {
    return service.getById(id);
  }

  @GetMapping("/{id}/similar")
  Map<String, Object> similar(@PathVariable String id) {
    return service.similar(id);
  }
}
