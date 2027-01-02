package app.usomi.borrow;

import app.usomi.book.Book;
import app.usomi.book.BookRepository;
import app.usomi.common.ApiException;
import app.usomi.common.Pages;
import app.usomi.common.Strings;
import app.usomi.notify.EmailService;
import app.usomi.user.User;
import app.usomi.user.UserRepository;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.data.domain.PageRequest;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/** Port of borrowing.controller.js (physical-copy loans). Admin routes are guarded in SecurityConfig. */
@RestController
@RequestMapping("/api/borrowing")
public class BorrowController {
  private static final int DEFAULT_LOAN_DAYS = 14;
  private static final Set<String> OPEN = Set.of("pending", "approved", "active");
  private static final Set<String> TRANSITIONS = Set.of("approved", "rejected", "active", "returned");

  private final BorrowRequestRepository loans;
  private final BookRepository books;
  private final UserRepository users;
  private final EmailService email;

  public BorrowController(BorrowRequestRepository loans, BookRepository books, UserRepository users, EmailService email) {
    this.loans = loans;
    this.books = books;
    this.users = users;
    this.email = email;
  }

  @PostMapping
  @Transactional
  public ResponseEntity<Map<String, Object>> request(@AuthenticationPrincipal User user, @RequestBody Map<String, Object> body) {
    String bookId = Strings.str(body.get("bookId"));
    if (Strings.blank(bookId)) throw ApiException.badRequest("bookId is required.");
    Book book = books.findById(bookId).orElseThrow(() -> ApiException.notFound("Book not found."));
    if (loans.findFirstByUserIdAndBookIdAndStatusIn(user.id, bookId, OPEN).isPresent()) {
      throw new ApiException(HttpStatus.CONFLICT, "You already have an active request for this book.");
    }
    BorrowRequest r = new BorrowRequest();
    r.userId = user.id;
    r.bookId = bookId;
    r.bookTitle = book.title;
    r.bookAuthor = book.author;
    r.bookCoverUrl = book.coverUrl;
    r = loans.save(r);
    email.sendBorrowRequestNotification(user, book);
    return ResponseEntity.status(HttpStatus.CREATED).body(Map.of("request", r));
  }

  @GetMapping("/my")
  @Transactional
  public Map<String, Object> mine(@AuthenticationPrincipal User user) {
    loans.markOverdueForUser(user.id, Instant.now());
    return Map.of("loans", loans.findByUserIdOrderByCreatedAtDesc(user.id));
  }

  @DeleteMapping("/{id}")
  @Transactional
  public Map<String, Object> cancel(@AuthenticationPrincipal User user, @PathVariable String id) {
    BorrowRequest loan = loans.findByIdAndUserId(id, user.id).orElseThrow(() -> ApiException.notFound("Request not found."));
    if (!"pending".equals(loan.status)) throw ApiException.badRequest("Only pending requests can be cancelled.");
    loans.delete(loan);
    return Map.of("message", "Request cancelled.");
  }

  @PostMapping("/{id}/renew")
  @Transactional
  public Map<String, Object> renew(@AuthenticationPrincipal User user, @PathVariable String id) {
    BorrowRequest loan = loans.findByIdAndUserId(id, user.id).orElseThrow(() -> ApiException.notFound("Loan not found."));
    if (!Set.of("active", "overdue").contains(loan.status)) throw ApiException.badRequest("Only active loans can be renewed.");
    if (loan.renewalCount >= 2) throw ApiException.badRequest("Maximum renewals reached.");
    loan.renewalRequested = true;
    loans.save(loan);
    return Map.of("message", "Renewal request submitted.");
  }

  @GetMapping
  @Transactional(readOnly = true)
  public Map<String, Object> all(@RequestParam(defaultValue = "") String status, @RequestParam(required = false) String page,
      @RequestParam(required = false) String limit) {
    Pages p = Pages.of(page, limit, 20, 100);
    List<BorrowRequest> rows = loans.adminList(status, PageRequest.of(p.page() - 1, p.limit()));
    Map<String, User> byId = new HashMap<>();
    users.findAllById(rows.stream().map(r -> r.userId).distinct().toList()).forEach(u -> byId.put(u.id, u));
    List<Map<String, Object>> out = new ArrayList<>();
    for (BorrowRequest r : rows) {
      Map<String, Object> m = toMap(r);
      User u = byId.get(r.userId);
      Map<String, Object> um = new LinkedHashMap<>();
      if (u != null) {
        um.put("name", u.name);
        um.put("email", u.email);
        um.put("studentId", u.studentId);
        um.put("faculty", u.faculty);
        um.put("avatar", u.avatar);
      }
      m.put("user", u == null ? null : um);
      out.add(m);
    }
    long total = loans.adminCount(status);
    Map<String, Object> body = new LinkedHashMap<>();
    body.put("loans", out);
    body.put("total", total);
    body.put("page", p.page());
    body.put("pages", p.pages(total));
    return body;
  }

  @GetMapping("/stats")
  public Map<String, Object> stats() {
    Map<String, Object> s = new LinkedHashMap<>();
    for (String st : List.of("pending", "active", "overdue", "returned")) s.put(st, loans.countByStatus(st));
    return Map.of("stats", s);
  }

  @PatchMapping("/{id}")
  @Transactional
  public Map<String, Object> update(@PathVariable String id, @RequestBody Map<String, Object> body) {
    String status = Strings.str(body.get("status"));
    if (!TRANSITIONS.contains(status)) throw ApiException.badRequest("Invalid status: " + status);
    String notes = Strings.str(body.get("adminNotes"));
    String shelf = Strings.str(body.get("shelfLocation"));
    Integer days = Strings.toInt(body.get("loanDays"));
    Duration loanLength = Duration.ofDays(days == null || days <= 0 ? DEFAULT_LOAN_DAYS : days);

    BorrowRequest loan = loans.findById(id).orElseThrow(() -> ApiException.notFound("Loan not found."));
    User student = users.findById(loan.userId).orElse(null);
    loan.status = status;
    if (!Strings.blank(notes)) loan.adminNotes = notes;
    if (!Strings.blank(shelf)) loan.shelfLocation = shelf;

    switch (status) {
      case "approved" -> {
        loan.approvedAt = Instant.now();
        loan.dueDate = Instant.now().plus(loanLength);
        if (student != null) email.sendBorrowApproved(student, loan, loan.dueDate, blankToNull(shelf), blankToNull(notes));
      }
      case "rejected" -> {
        if (student != null) email.sendBorrowRejected(student, loan, blankToNull(notes));
      }
      case "returned" -> {
        if (loan.renewalRequested) { // approving a renewal extends instead of closing
          loan.status = "active";
          loan.renewalRequested = false;
          loan.renewalCount += 1;
          loan.dueDate = Instant.now().plus(loanLength);
        } else {
          loan.returnedAt = Instant.now();
        }
      }
      default -> { }
    }
    return Map.of("loan", loans.save(loan));
  }

  private static String blankToNull(String s) {
    return Strings.blank(s) ? null : s;
  }

  private static Map<String, Object> toMap(BorrowRequest r) {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", r.id);
    m.put("userId", r.userId);
    m.put("bookId", r.bookId);
    m.put("bookTitle", r.bookTitle);
    m.put("bookAuthor", r.bookAuthor);
    m.put("bookCoverUrl", r.bookCoverUrl);
    m.put("shelfLocation", r.shelfLocation);
    m.put("status", r.status);
    m.put("approvedAt", r.approvedAt);
    m.put("dueDate", r.dueDate);
    m.put("returnedAt", r.returnedAt);
    m.put("adminNotes", r.adminNotes);
    m.put("renewalRequested", r.renewalRequested);
    m.put("renewalCount", r.renewalCount);
    m.put("createdAt", r.createdAt);
    m.put("updatedAt", r.updatedAt);
    return m;
  }
}
