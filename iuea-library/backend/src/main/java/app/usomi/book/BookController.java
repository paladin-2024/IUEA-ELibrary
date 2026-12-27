package app.usomi.book;

import app.usomi.common.Pages;
import app.usomi.user.User;
import java.time.Duration;
import java.util.Map;
import org.springframework.core.io.FileSystemResource;
import org.springframework.core.io.Resource;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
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
  private final BookFiles files;

  public BookController(BookService service, BookFiles files) {
    this.service = service;
    this.files = files;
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

  @GetMapping("/{id}/file")
  ResponseEntity<Resource> file(@PathVariable String id) {
    return ResponseEntity.ok().contentType(MediaType.valueOf("application/epub+zip"))
        .cacheControl(CacheControl.maxAge(Duration.ofDays(7)).cachePublic())
        .body(new FileSystemResource(files.epub(id)));
  }

  @GetMapping("/{id}/similar")
  Map<String, Object> similar(@PathVariable String id) {
    return service.similar(id);
  }
}
