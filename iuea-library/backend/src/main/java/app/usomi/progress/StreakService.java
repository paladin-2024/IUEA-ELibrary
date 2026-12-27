package app.usomi.progress;

import app.usomi.user.User;
import app.usomi.user.UserRepository;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** Port of streaks.controller.js: streak days, XP and badges, computed in Kampala time. */
@Service
public class StreakService {
  private static final Logger log = LoggerFactory.getLogger(StreakService.class);
  static final ZoneId ZONE = ZoneId.of("Africa/Kampala");

  public record Badge(String id, String label, String desc, int xp) {}

  public static final Map<String, Badge> BADGES = badges();

  private final UserRepository users;
  private final UserProgressRepository progress;

  public StreakService(UserRepository users, UserProgressRepository progress) {
    this.users = users;
    this.progress = progress;
  }

  public Map<String, Object> get(String userId) {
    User u = users.findById(userId).orElseThrow(() -> app.usomi.common.ApiException.notFound("User not found."));
    List<String> earned = u.badges == null ? List.of() : u.badges;
    List<Badge> details = earned.stream().map(BADGES::get).filter(java.util.Objects::nonNull).toList();
    List<Map<String, Object>> all = new ArrayList<>();
    for (Badge b : BADGES.values()) {
      Map<String, Object> m = new LinkedHashMap<>();
      m.put("id", b.id());
      m.put("label", b.label());
      m.put("desc", b.desc());
      m.put("xp", b.xp());
      m.put("earned", earned.contains(b.id()));
      all.add(m);
    }
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("currentStreak", u.currentStreak);
    out.put("longestStreak", u.longestStreak);
    out.put("lastReadDate", u.lastReadDate);
    out.put("totalXp", u.totalXp);
    out.put("totalReadingMinutes", u.totalReadingMinutes);
    out.put("readingGoal", u.readingGoal);
    out.put("badges", details);
    out.put("allBadges", all);
    return out;
  }

  /** Fire-and-forget after a progress save, like the Express version. */
  @Async
  @Transactional
  public void record(String userId, int minutesRead, boolean completed, String language, Instant startedAt) {
    try {
      User user = users.findById(userId).orElse(null);
      if (user == null) return;
      Instant now = Instant.now();
      LocalDate today = LocalDate.ofInstant(now, ZONE);
      Long diff = user.lastReadDate == null ? null
          : ChronoUnit.DAYS.between(LocalDate.ofInstant(user.lastReadDate, ZONE), today);

      int streak = user.currentStreak;
      if (diff == null || diff > 1) streak = 1;
      else if (diff == 1) streak += 1;

      int xp = minutesRead / 5 + (completed ? BADGES.get("first_book").xp() : 0);
      Set<String> earned = new LinkedHashSet<>(user.badges == null ? List.of() : user.badges);
      if (streak >= 3) earned.add("streak_3");
      if (streak >= 7) earned.add("streak_7");
      if (streak >= 30) earned.add("streak_30");
      int hour = now.atZone(ZONE).getHour();
      if (hour >= 22 || hour <= 2) earned.add("night_owl");
      if (completed) {
        earned.add("first_book");
        long done = progress.countByUserIdAndIsCompletedTrue(userId);
        if (done >= 10) earned.add("book_worm");
        if (done >= 25) earned.add("scholar");
        if (startedAt != null && startedAt.isAfter(now.minus(1, ChronoUnit.DAYS))) earned.add("speed_reader");
      }
      List<String> langs = new ArrayList<>(user.preferredLanguages == null ? List.of() : user.preferredLanguages);
      if (language != null && !"English".equals(language) && !langs.contains(language)) {
        langs.add(language);
        if (langs.size() >= 3) earned.add("polyglot");
      }
      user.currentStreak = streak;
      user.longestStreak = Math.max(user.longestStreak, streak);
      user.lastReadDate = now;
      user.totalXp += xp;
      user.badges = new ArrayList<>(earned);
      user.totalReadingMinutes += minutesRead;
      user.preferredLanguages = langs;
      users.save(user);
    } catch (RuntimeException e) {
      log.error("[streaks] update failed: {}", e.getMessage());
    }
  }

  private static Map<String, Badge> badges() {
    Map<String, Badge> m = new LinkedHashMap<>();
    for (Badge b : List.of(
        new Badge("first_book", "First Chapter", "Completed your first book", 50),
        new Badge("streak_3", "On a Roll", "3-day reading streak", 30),
        new Badge("streak_7", "Week Warrior", "7-day reading streak", 100),
        new Badge("streak_30", "Reading Machine", "30-day reading streak", 500),
        new Badge("night_owl", "Night Owl", "Read between 10pm and 2am", 20),
        new Badge("speed_reader", "Speed Reader", "Read a book in under 24 hours", 75),
        new Badge("polyglot", "Polyglot", "Read in 3+ languages", 150),
        new Badge("book_worm", "Book Worm", "Read 10 books", 200),
        new Badge("scholar", "Scholar", "Read 25 books", 500))) {
      m.put(b.id(), b);
    }
    return m;
  }
}
