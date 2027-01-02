package app.usomi.jobs;

import app.usomi.book.BookRepository;
import app.usomi.borrow.BorrowRequestRepository;
import app.usomi.config.AppProperties;
import app.usomi.external.GutenbergCatalog;
import app.usomi.external.StandardCatalog;
import app.usomi.notify.EmailService;
import app.usomi.notify.PushService;
import app.usomi.podcast.PodcastService;
import app.usomi.progress.UserProgress;
import app.usomi.progress.UserProgressRepository;
import app.usomi.user.User;
import app.usomi.user.UserRepository;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/** The node-cron jobs from server.js, on the same schedules (server time zone: Africa/Kampala). */
@Component
public class ScheduledJobs {
  private static final Logger log = LoggerFactory.getLogger(ScheduledJobs.class);
  private static final String ZONE = "Africa/Kampala";

  private final AppProperties props;
  private final PodcastService podcasts;
  private final GutenbergCatalog catalog;
  private final StandardCatalog standard;
  private final UserRepository users;
  private final UserProgressRepository progress;
  private final BorrowRequestRepository loans;
  private final BookRepository books;
  private final PushService push;
  private final EmailService email;

  public ScheduledJobs(AppProperties props, PodcastService podcasts, GutenbergCatalog catalog, StandardCatalog standard, UserRepository users, UserProgressRepository progress,
      BorrowRequestRepository loans, BookRepository books, PushService push, EmailService email) {
    this.props = props;
    this.podcasts = podcasts;
    this.catalog = catalog;
    this.standard = standard;
    this.users = users;
    this.progress = progress;
    this.loans = loans;
    this.books = books;
    this.push = push;
    this.email = email;
  }

  @EventListener(ApplicationReadyEvent.class)
  public void onStartup() {
    if (!props.jobs().enabled()) return;
    Thread.ofVirtual().start(() -> {
      if (catalog.size() == 0) catalog.refresh();
      standard.refresh();
      podcasts.seedIfMissing();
      syncPodcasts();
    });
  }

  @Scheduled(cron = "0 0 */6 * * *", zone = ZONE)
  public void syncPodcasts() {
    if (!props.jobs().enabled()) return;
    podcasts.syncAll();
    // Charts take seconds to build; have them ready before anyone asks.
    PodcastService.CATEGORIES.forEach(topic -> podcasts.live("", topic));
  }

  /** Gutenberg publishes a new catalogue file every weekend. */
  @Scheduled(cron = "0 0 3 * * MON", zone = ZONE)
  public void refreshCatalog() {
    if (!props.jobs().enabled()) return;
    catalog.refresh();
    standard.link();
  }

  /** Standard Ebooks releases a few books a week. */
  @Scheduled(cron = "0 30 3 * * *", zone = ZONE)
  public void refreshEditions() {
    if (props.jobs().enabled()) standard.refresh();
  }

  /** 7pm: nudge readers who haven't opened their current book for a day (one query, not one per user). */
  @Scheduled(cron = "0 0 19 * * *", zone = ZONE)
  public void readingReminders() {
    if (!props.jobs().enabled() || !push.enabled()) return;
    List<UserProgress> stale = progress.findStaleReaders(Instant.now().minus(1, ChronoUnit.DAYS));
    Map<String, String> titles = new HashMap<>();
    books.findAllById(stale.stream().map(p -> p.bookId).distinct().toList()).forEach(b -> titles.put(b.id, b.title));
    for (UserProgress p : stale) {
      String title = titles.get(p.bookId);
      if (title != null) push.sendReadingReminder(p.userId, title);
    }
  }

  @Scheduled(cron = "0 0 1 * * *", zone = ZONE)
  @Transactional
  public void markOverdue() {
    if (!props.jobs().enabled()) return;
    int n = loans.markOverdue(Instant.now());
    if (n > 0) log.info("[cron] marked {} loan(s) overdue", n);
  }

  @Scheduled(cron = "0 0 8 * * SUN", zone = ZONE)
  public void weeklyDigest() {
    if (!props.jobs().enabled()) return;
    Instant weekAgo = Instant.now().minus(7, ChronoUnit.DAYS);
    for (User u : users.findByIsActiveTrue()) {
      try {
        List<UserProgress> week = progress.findByUserIdAndLastReadAtGreaterThanEqual(u.id, weekAgo);
        if (week.isEmpty()) continue;
        int done = (int) week.stream().filter(p -> p.isCompleted).count();
        int minutes = week.stream().mapToInt(p -> p.totalReadingMinutes).sum();
        String top = week.stream().max((a, b) -> Integer.compare(a.totalReadingMinutes, b.totalReadingMinutes))
            .flatMap(p -> books.findById(p.bookId)).map(b -> b.title).orElse(null);
        push.sendWeeklyDigest(u.id, done, minutes, week.size());
        email.sendWeeklyDigest(u, done, minutes, week.size(), top);
      } catch (RuntimeException e) {
        log.error("[cron] weekly digest for {} failed: {}", u.id, e.getMessage());
      }
    }
  }
}
