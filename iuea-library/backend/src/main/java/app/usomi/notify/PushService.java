package app.usomi.notify;

import app.usomi.book.Book;
import app.usomi.config.AppProperties;
import app.usomi.user.User;
import app.usomi.user.UserRepository;
import com.google.auth.oauth2.ServiceAccountCredentials;
import com.google.firebase.FirebaseApp;
import com.google.firebase.FirebaseOptions;
import com.google.firebase.messaging.AndroidConfig;
import com.google.firebase.messaging.ApnsConfig;
import com.google.firebase.messaging.Aps;
import com.google.firebase.messaging.FirebaseMessaging;
import com.google.firebase.messaging.FirebaseMessagingException;
import com.google.firebase.messaging.Message;
import com.google.firebase.messaging.MessagingErrorCode;
import com.google.firebase.messaging.MulticastMessage;
import com.google.firebase.messaging.Notification;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

/** Port of firebase.service.js. A no-op (with a log line) when Firebase credentials are absent. */
@Service
public class PushService {
  private static final Logger log = LoggerFactory.getLogger(PushService.class);
  private static final Set<MessagingErrorCode> STALE =
      Set.of(MessagingErrorCode.UNREGISTERED, MessagingErrorCode.INVALID_ARGUMENT);

  private final UserRepository users;
  private final FirebaseMessaging messaging;

  public PushService(AppProperties props, UserRepository users) {
    this.users = users;
    this.messaging = init(props.firebase());
  }

  private static FirebaseMessaging init(AppProperties.Firebase fb) {
    if (!fb.configured()) {
      log.info("Firebase not configured; push notifications disabled");
      return null;
    }
    try {
      var creds = ServiceAccountCredentials.fromPkcs8(
          null, fb.clientEmail(), fb.privateKey().replace("\\n", "\n"), null, null);
      FirebaseApp app = FirebaseApp.getApps().isEmpty()
          ? FirebaseApp.initializeApp(FirebaseOptions.builder().setCredentials(creds).setProjectId(fb.projectId()).build())
          : FirebaseApp.getInstance();
      return FirebaseMessaging.getInstance(app);
    } catch (Exception e) {
      log.error("Firebase init failed: {}", e.getMessage());
      return null;
    }
  }

  public boolean enabled() {
    return messaging != null;
  }

  /** Admin broadcast; returns the number of devices targeted. */
  public int sendMulticast(List<String> tokens, String title, String body, Map<String, ?> data) {
    if (messaging == null || tokens.isEmpty()) return tokens.size();
    for (int i = 0; i < tokens.size(); i += 500) { // FCM multicast limit
      var batch = tokens.subList(i, Math.min(tokens.size(), i + 500));
      try {
        messaging.sendEachForMulticast(MulticastMessage.builder()
            .addAllTokens(batch)
            .setNotification(Notification.builder().setTitle(title).setBody(body).build())
            .putAllData(stringify(data))
            .setAndroidConfig(AndroidConfig.builder().setPriority(AndroidConfig.Priority.HIGH).build())
            .setApnsConfig(ApnsConfig.builder().setAps(Aps.builder().setSound("default").build()).build())
            .build());
      } catch (FirebaseMessagingException e) {
        log.error("[push] multicast error: {}", e.getMessage());
      }
    }
    return tokens.size();
  }

  /** The switches on the app's Notifications screen. Unset means on, except "silenced". */
  public static boolean wants(User user, String pref) {
    Map<String, Object> prefs = user.notificationPrefs == null ? Map.of() : user.notificationPrefs;
    return !Boolean.TRUE.equals(prefs.get("silenced")) && !Boolean.FALSE.equals(prefs.get(pref));
  }

  /** Sends to every token on the user's record and clears the ones Firebase rejects. */
  private void sendToUser(String userId, String pref, String title, String body, Map<String, ?> data) {
    if (messaging == null) return;
    User user = users.findById(userId).orElse(null);
    if (user == null || !wants(user, pref)) return;
    Set<String> tokens = new LinkedHashSet<>();
    for (String t : new String[] {user.fcmTokenMobile, user.fcmTokenWeb, user.fcmToken}) if (t != null) tokens.add(t);
    List<String> stale = new ArrayList<>();
    for (String token : tokens) {
      try {
        messaging.send(Message.builder().setToken(token)
            .setNotification(Notification.builder().setTitle(title).setBody(body).build())
            .putAllData(stringify(data))
            .setAndroidConfig(AndroidConfig.builder().setPriority(AndroidConfig.Priority.HIGH).build())
            .setApnsConfig(ApnsConfig.builder().setAps(Aps.builder().setSound("default").build()).build())
            .build());
      } catch (FirebaseMessagingException e) {
        if (STALE.contains(e.getMessagingErrorCode())) stale.add(token);
        else log.error("[push] token …{} error: {}", token.substring(Math.max(0, token.length() - 8)), e.getMessage());
      }
    }
    if (!stale.isEmpty()) {
      if (stale.contains(user.fcmTokenMobile)) user.fcmTokenMobile = null;
      if (stale.contains(user.fcmTokenWeb)) user.fcmTokenWeb = null;
      if (stale.contains(user.fcmToken)) user.fcmToken = null;
      users.save(user);
    }
  }

  @Async
  public void notifyNewBook(Book book) {
    if (messaging == null) return;
    for (User u : users.findReadersOf(book.category)) {
      sendToUser(u.id, "newArrivals", "New in " + book.category, book.title + " by " + book.author + " is ready to read.",
          Map.of("type", "new_book", "bookId", book.id));
    }
  }

  public void sendReadingReminder(String userId, String bookTitle) {
    sendToUser(userId, "readingRemind", "Your book kept your place", "Pick up " + bookTitle + " where you left off.",
        Map.of("type", "reading_reminder"));
  }

  public void sendWeeklyDigest(String userId, int booksRead, int minutesRead, int sessions) {
    String time = minutesRead >= 60 ? (minutesRead / 60) + "h " + (minutesRead % 60) + "m" : minutesRead + "m";
    sendToUser(userId, "weeklySummary", "Your week in reading", "You read " + time + " this week across " + sessions + " sessions.",
        Map.of("type", "weekly_digest", "booksRead", booksRead, "minutesRead", minutesRead, "sessions", sessions));
  }

  private static Map<String, String> stringify(Map<String, ?> data) {
    Map<String, String> out = new LinkedHashMap<>();
    if (data != null) data.forEach((k, v) -> out.put(k, Objects.toString(v)));
    return out;
  }
}
