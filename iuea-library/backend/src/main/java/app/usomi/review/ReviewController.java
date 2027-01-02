package app.usomi.review;

import app.usomi.book.Book;
import app.usomi.book.BookRepository;
import app.usomi.common.ApiException;
import app.usomi.common.Pages;
import app.usomi.progress.UserProgressRepository;
import app.usomi.user.User;
import app.usomi.user.UserRepository;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/reviews")
public class ReviewController {
  public record AddReview(
      @NotNull(message = "Rating must be between 1 and 5.") @Min(value = 1, message = "Rating must be between 1 and 5.")
      @Max(value = 5, message = "Rating must be between 1 and 5.") Integer rating,
      @Size(max = 2000) String text) {}

  public record VoteHelpful(@NotBlank(message = "reviewId is required.") String reviewId) {}

  private final ReviewRepository reviews;
  private final UserProgressRepository progress;
  private final BookRepository books;
  private final UserRepository users;

  public ReviewController(ReviewRepository reviews, UserProgressRepository progress, BookRepository books, UserRepository users) {
    this.reviews = reviews;
    this.progress = progress;
    this.books = books;
    this.users = users;
  }

  @PostMapping("/{bookId}")
  @Transactional
  public ResponseEntity<Map<String, Object>> add(@AuthenticationPrincipal User user, @PathVariable String bookId,
      @Valid @RequestBody AddReview req) {
    if (!books.existsById(bookId)) throw ApiException.notFound("Book not found.");
    boolean verified = progress.findByUserIdAndBookId(user.id, bookId).map(p -> p.percentComplete >= 30).orElse(false);
    Review r = reviews.findByUserIdAndBookId(user.id, bookId).orElseGet(() -> {
      Review nr = new Review();
      nr.userId = user.id;
      nr.bookId = bookId;
      return nr;
    });
    r.rating = req.rating();
    r.text = req.text() == null ? "" : req.text().trim();
    r.isVerified = verified;
    r = reviews.saveAndFlush(r);
    recalc(bookId);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("review", r));
  }

  @GetMapping("/{bookId}")
  @Transactional(readOnly = true)
  public Map<String, Object> list(@AuthenticationPrincipal User user, @PathVariable String bookId,
      @RequestParam(defaultValue = "recent") String sort, @RequestParam(required = false) String page,
      @RequestParam(required = false) String limit) {
    Pages p = Pages.of(page, limit, 10, 50);
    List<Review> rows;
    if ("helpful".equals(sort)) {
      rows = reviews.findMostHelpful(bookId, p.offset(), p.limit());
    } else {
      Sort order = switch (sort) {
        case "highest" -> Sort.by(Sort.Direction.DESC, "rating");
        case "lowest" -> Sort.by(Sort.Direction.ASC, "rating");
        default -> Sort.by(Sort.Direction.DESC, "createdAt");
      };
      rows = reviews.findByBookId(bookId, PageRequest.of(p.page() - 1, p.limit(), order));
    }
    Map<String, User> authors = new HashMap<>();
    users.findAllById(rows.stream().map(r -> r.userId).distinct().toList()).forEach(u -> authors.put(u.id, u));

    List<Map<String, Object>> out = new ArrayList<>();
    for (Review r : rows) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", r.id);
      m.put("userId", r.userId);
      m.put("bookId", r.bookId);
      m.put("rating", r.rating);
      m.put("text", r.text);
      m.put("isVerified", r.isVerified);
      m.put("helpfulVotes", r.helpfulVotes);
      m.put("createdAt", r.createdAt);
      m.put("updatedAt", r.updatedAt);
      User a = authors.get(r.userId);
      Map<String, Object> au = new LinkedHashMap<>();
      au.put("name", a == null ? null : a.name);
      au.put("avatar", a == null ? null : a.avatar);
      au.put("faculty", a == null ? null : a.faculty);
      m.put("user", au);
      m.put("helpfulCount", r.helpfulVotes.size());
      m.put("votedHelpful", r.helpfulVotes.contains(user.id));
      out.add(m);
    }
    Map<String, Integer> breakdown = new LinkedHashMap<>();
    for (int i = 5; i >= 1; i--) breakdown.put(String.valueOf(i), 0);
    for (Object[] row : reviews.ratingBreakdown(bookId)) breakdown.put(String.valueOf(row[0]), ((Number) row[1]).intValue());

    Map<String, Object> body = new LinkedHashMap<>();
    body.put("reviews", out);
    body.put("total", reviews.countByBookId(bookId));
    body.put("ratingBreakdown", breakdown);
    return body;
  }

  @DeleteMapping("/{bookId}")
  @Transactional
  public Map<String, Object> delete(@AuthenticationPrincipal User user, @PathVariable String bookId) {
    // Admins clear every review on the book (Express behaviour); others only their own.
    int n = reviews.deleteForBook(bookId, user.isAdmin() ? null : user.id);
    if (n == 0) throw ApiException.notFound("Review not found.");
    recalc(bookId);
    return Map.of("message", "Review deleted.");
  }

  @PostMapping("/{bookId}/helpful")
  @Transactional
  public Map<String, Object> helpful(@AuthenticationPrincipal User user, @PathVariable String bookId,
      @Valid @RequestBody VoteHelpful req) {
    Review r = reviews.findByIdAndBookId(req.reviewId(), bookId).orElseThrow(() -> ApiException.notFound("Review not found."));
    boolean voted = r.helpfulVotes.contains(user.id);
    List<String> votes = new ArrayList<>(r.helpfulVotes);
    if (voted) votes.remove(user.id);
    else votes.add(user.id);
    r.helpfulVotes = votes;
    reviews.save(r);
    return Map.of("helpfulCount", votes.size(), "voted", !voted);
  }

  @GetMapping("/my/{bookId}")
  public Map<String, Object> mine(@AuthenticationPrincipal User user, @PathVariable String bookId) {
    Map<String, Object> out = new HashMap<>();
    out.put("review", reviews.findByUserIdAndBookId(user.id, bookId).orElse(null));
    return out;
  }

  private void recalc(String bookId) {
    reviews.flush();
    Object[] agg = reviews.aggregate(bookId).get(0);
    Book book = books.findById(bookId).orElse(null);
    if (book == null) return;
    book.rating = agg[0] == null ? 0 : Math.round(((Number) agg[0]).doubleValue() * 10) / 10.0;
    book.ratingCount = agg[1] == null ? 0 : ((Number) agg[1]).intValue();
    books.save(book);
  }
}
