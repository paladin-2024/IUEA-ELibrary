package app.usomi.notify;

import static org.assertj.core.api.Assertions.assertThat;

import app.usomi.user.User;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PushPrefsTest {
  private static boolean wants(Map<String, Object> prefs) {
    User u = new User();
    u.notificationPrefs = prefs;
    return PushService.wants(u, "newArrivals");
  }

  @Test
  void switchesDecide() {
    assertThat(wants(null)).isTrue();
    assertThat(wants(Map.of())).isTrue();
    assertThat(wants(Map.of("newArrivals", false))).isFalse();
    assertThat(wants(Map.of("weeklySummary", false))).isTrue();
    assertThat(wants(Map.of("silenced", true, "newArrivals", true))).isFalse();
  }
}
