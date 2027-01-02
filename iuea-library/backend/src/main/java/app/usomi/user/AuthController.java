package app.usomi.user;

import jakarta.validation.Valid;
import java.util.Map;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

@RestController
public class AuthController {
  private final AuthService auth;
  private final UserRepository users;

  public AuthController(AuthService auth, UserRepository users) {
    this.auth = auth;
    this.users = users;
  }

  @PostMapping("/api/auth/register")
  ResponseEntity<Map<String, Object>> register(@Valid @RequestBody AuthDtos.Register req) {
    Map<String, Object> out = auth.register(req);
    boolean created = String.valueOf(out.get("message")).startsWith("Account created");
    return ResponseEntity.status(created ? HttpStatus.CREATED : HttpStatus.OK).body(out);
  }

  @PostMapping("/api/auth/verify-email")
  Map<String, Object> verifyEmail(@Valid @RequestBody AuthDtos.VerifyEmail req) {
    return auth.verifyEmail(req);
  }

  @PostMapping("/api/auth/resend-otp")
  Map<String, Object> resendOtp(@Valid @RequestBody AuthDtos.EmailOnly req) {
    return auth.resendOtp(req);
  }

  @PostMapping("/api/auth/login")
  Map<String, Object> login(@Valid @RequestBody AuthDtos.Login req) {
    return auth.login(req);
  }

  @PostMapping("/api/auth/google")
  Map<String, Object> google(@Valid @RequestBody AuthDtos.Google req) {
    return auth.google(req);
  }

  @GetMapping("/api/auth/me")
  User me(@AuthenticationPrincipal User user) {
    return user;
  }

  @PutMapping("/api/auth/me")
  User updateMe(@AuthenticationPrincipal User user, @RequestBody Map<String, Object> body) {
    return auth.updateMe(user, body);
  }

  @PostMapping(value = "/api/auth/avatar", consumes = "multipart/form-data")
  User avatar(@AuthenticationPrincipal User user, @RequestParam(value = "avatar", required = false) MultipartFile file) {
    return auth.uploadAvatar(user, file);
  }

  @PostMapping("/api/auth/fcm-token")
  Map<String, Object> fcm(@AuthenticationPrincipal User user, @Valid @RequestBody AuthDtos.FcmToken req) {
    auth.updateFcmToken(user, req);
    return Map.of("message", "FCM token updated.");
  }

  @PostMapping("/api/auth/forgot-password")
  Map<String, Object> forgot(@Valid @RequestBody AuthDtos.EmailOnly req) {
    return auth.forgotPassword(req);
  }

  @PostMapping("/api/auth/reset-password")
  Map<String, Object> reset(@Valid @RequestBody AuthDtos.ResetPassword req) {
    return auth.resetPassword(req);
  }

  @GetMapping("/api/profile/notification-prefs")
  Map<String, Object> prefs(@AuthenticationPrincipal User user) {
    return Map.of("prefs", users.findById(user.id).map(u -> u.notificationPrefs).orElse(Map.of()));
  }

  @PatchMapping("/api/profile/notification-prefs")
  Map<String, Object> updatePrefs(@AuthenticationPrincipal User user, @Valid @RequestBody AuthDtos.NotificationPrefs req) {
    return auth.updateNotificationPrefs(user, req.prefs());
  }
}

@RestController
@RequestMapping
class HealthController {
  @GetMapping("/health")
  Map<String, Object> health() {
    return Map.of("status", "ok", "app", "Usomi API", "version", "1.0.0", "timestamp", java.time.Instant.now());
  }
}
