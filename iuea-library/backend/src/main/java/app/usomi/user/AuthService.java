package app.usomi.user;

import app.usomi.common.ApiException;
import app.usomi.common.Validation;
import app.usomi.config.AppProperties;
import app.usomi.notify.EmailService;
import app.usomi.security.JwtService;
import app.usomi.storage.StorageService;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdToken;
import com.google.api.client.googleapis.auth.oauth2.GoogleIdTokenVerifier;
import com.google.api.client.http.javanet.NetHttpTransport;
import com.google.api.client.json.gson.GsonFactory;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;

/** Port of auth.controller.js: OTP sign-up, lockout after 5 bad passwords, Google sign-in, reset. */
@Service
public class AuthService {
  private static final Logger log = LoggerFactory.getLogger(AuthService.class);
  private static final int MAX_LOGIN_ATTEMPTS = 5;
  private static final Duration LOCK = Duration.ofMinutes(30);
  private static final Duration OTP_TTL = Duration.ofMinutes(10);
  private static final SecureRandom RANDOM = new SecureRandom();

  private final UserRepository users;
  private final PasswordEncoder encoder;
  private final JwtService jwt;
  private final EmailService email;
  private final StorageService storage;
  private final AppProperties props;
  private final GoogleIdTokenVerifier googleVerifier;

  public AuthService(UserRepository users, PasswordEncoder encoder, JwtService jwt, EmailService email,
      StorageService storage, AppProperties props) {
    this.users = users;
    this.encoder = encoder;
    this.jwt = jwt;
    this.email = email;
    this.storage = storage;
    this.props = props;
    this.googleVerifier = new GoogleIdTokenVerifier.Builder(new NetHttpTransport(), GsonFactory.getDefaultInstance())
        .setAudience(props.googleAudiences()).build();
  }

  @Transactional
  public Map<String, Object> register(AuthDtos.Register req) {
    String mail = req.email().trim().toLowerCase();
    User existing = users.findByEmail(mail).orElse(null);
    if (existing != null) {
      if (!existing.emailVerified) {
        issueVerifyOtp(existing);
        return pending(existing.email, "Account pending verification. A new code has been sent to your email.");
      }
      throw new ApiException(HttpStatus.CONFLICT, "Email already registered.");
    }
    User user = new User();
    user.name = req.name().trim();
    user.email = mail;
    user.passwordHash = encoder.encode(req.password());
    user.studentId = blankToNull(req.studentId());
    user.faculty = blankToNull(req.faculty());
    user.emailVerified = false;
    users.save(user);
    issueVerifyOtp(user);
    return pending(user.email, "Account created. Please check your email for a 6-digit verification code.");
  }

  @Transactional
  public Map<String, Object> verifyEmail(AuthDtos.VerifyEmail req) {
    User user = users.findByEmail(req.email().trim().toLowerCase())
        .orElseThrow(() -> ApiException.badRequest("Invalid or expired code."));
    if (user.emailVerified) throw ApiException.badRequest("Email already verified.");
    if (user.emailOtp == null || !user.emailOtp.equals(req.otp().trim())
        || user.emailOtpExpiresAt == null || Instant.now().isAfter(user.emailOtpExpiresAt)) {
      throw ApiException.badRequest("Invalid or expired verification code.");
    }
    user.emailVerified = true;
    user.emailOtp = null;
    user.emailOtpExpiresAt = null;
    users.save(user);
    email.sendWelcome(user);
    return session(user);
  }

  @Transactional
  public Map<String, Object> resendOtp(AuthDtos.EmailOnly req) {
    users.findByEmail(req.email().trim().toLowerCase())
        .filter(u -> !u.emailVerified)
        .ifPresent(this::issueVerifyOtp);
    return Map.of("message", "If that email is pending verification, a new code has been sent.");
  }

  @Transactional(noRollbackFor = ApiException.class)
  public Map<String, Object> login(AuthDtos.Login req) {
    User user = users.findByEmail(req.email().trim().toLowerCase()).orElse(null);
    if (user == null || user.passwordHash == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid credentials.");

    if (user.lockedUntil != null && Instant.now().isBefore(user.lockedUntil)) {
      long mins = (long) Math.ceil(Duration.between(Instant.now(), user.lockedUntil).toSeconds() / 60.0);
      throw new ApiException(HttpStatus.LOCKED,
          "Account temporarily locked. Try again in " + mins + " minute" + (mins != 1 ? "s" : "") + ".");
    }
    if (!user.isActive) throw new ApiException(HttpStatus.FORBIDDEN, "Account suspended. Contact library support.");

    if (!encoder.matches(req.password(), user.passwordHash)) {
      int attempts = user.loginAttempts + 1;
      boolean lock = attempts >= MAX_LOGIN_ATTEMPTS;
      user.loginAttempts = attempts;
      user.lockedUntil = lock ? Instant.now().plus(LOCK) : null;
      users.save(user);
      if (lock) throw new ApiException(HttpStatus.LOCKED, "Too many failed attempts. Account locked for 30 minutes.");
      int remaining = MAX_LOGIN_ATTEMPTS - attempts;
      throw new ApiException(HttpStatus.UNAUTHORIZED,
          "Invalid credentials. " + remaining + " attempt" + (remaining != 1 ? "s" : "") + " remaining.");
    }
    if (user.loginAttempts > 0 || user.lockedUntil != null) {
      user.loginAttempts = 0;
      user.lockedUntil = null;
      users.save(user);
    }
    if (!user.emailVerified) {
      issueVerifyOtp(user);
      return pending(user.email, "Please verify your email. A new code has been sent.");
    }
    return session(user);
  }

  @Transactional
  public Map<String, Object> google(AuthDtos.Google req) {
    GoogleIdToken.Payload payload;
    try {
      GoogleIdToken token = googleVerifier.verify(req.idToken());
      if (token == null) throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid Google token.");
      payload = token.getPayload();
    } catch (ApiException e) {
      throw e;
    } catch (Exception e) {
      throw new ApiException(HttpStatus.UNAUTHORIZED, "Invalid Google token.");
    }
    String mail = payload.getEmail().toLowerCase();
    String picture = (String) payload.get("picture");
    boolean isNew = false;
    User user = users.findByEmail(mail).orElse(null);
    if (user == null) {
      isNew = true;
      user = new User();
      user.name = (String) payload.get("name");
      if (user.name == null) user.name = mail.substring(0, mail.indexOf('@'));
      user.email = mail;
      user.avatar = picture;
      user.emailVerified = true; // Google already verified the address
      users.save(user);
      email.sendWelcome(user);
    } else if (user.avatar == null && picture != null) {
      user.avatar = picture;
      users.save(user);
    }
    if (!user.isActive) throw new ApiException(HttpStatus.FORBIDDEN, "Account suspended. Contact library support.");
    Map<String, Object> out = session(user);
    out.put("isNewUser", isNew);
    return out;
  }

  @Transactional
  public User updateMe(User current, Map<String, Object> body) {
    Validation v = new Validation();
    User user = users.findById(current.id).orElseThrow();
    boolean any = false;
    if (body.containsKey("name")) {
      any = true;
      if (!(body.get("name") instanceof String s) || s.trim().length() < 2) v.add("name", "Name must be at least 2 characters.");
      else user.name = s.trim();
    }
    if (body.containsKey("faculty")) {
      any = true;
      Object f = body.get("faculty");
      if (f != null && !(f instanceof String)) v.add("faculty", "Expected string.");
      else user.faculty = f == null ? null : ((String) f).trim();
    }
    if (body.containsKey("avatar")) {
      any = true;
      Object a = body.get("avatar");
      if (a != null && !Validation.isUrl(a)) v.add("avatar", "Invalid url");
      else user.avatar = (String) a;
    }
    if (body.containsKey("readingGoal")) {
      any = true;
      if (!(body.get("readingGoal") instanceof Number n) || n.doubleValue() != Math.floor(n.doubleValue())
          || n.intValue() < 1 || n.intValue() > 365) v.add("readingGoal", "readingGoal must be an integer between 1 and 365.");
      else user.readingGoal = n.intValue();
    }
    if (body.containsKey("preferredLanguages")) {
      any = true;
      if (!(body.get("preferredLanguages") instanceof List<?> l)) v.add("preferredLanguages", "Expected array.");
      else user.preferredLanguages = l.stream().map(String::valueOf).collect(java.util.stream.Collectors.toCollection(java.util.ArrayList::new));
    }
    if (body.containsKey("readingPrefs")) {
      any = true;
      if (!(body.get("readingPrefs") instanceof Map<?, ?> m)) v.add("readingPrefs", "Expected object.");
      else {
        @SuppressWarnings("unchecked")
        Map<String, Object> prefs = (Map<String, Object>) m;
        user.readingPrefs = new LinkedHashMap<>(prefs);
      }
    }
    v.throwIfAny();
    if (!any) throw Validation.failed(Map.of());
    return users.save(user);
  }

  @Transactional
  public User uploadAvatar(User current, MultipartFile file) {
    if (file == null || file.isEmpty()) throw ApiException.badRequest("No image file provided.");
    if (file.getContentType() == null || !file.getContentType().startsWith("image/")) throw ApiException.badRequest("Must be an image.");
    if (file.getSize() > 5L * 1024 * 1024) throw new ApiException(HttpStatus.PAYLOAD_TOO_LARGE, "File too large.");
    User user = users.findById(current.id).orElseThrow();
    user.avatar = storage.uploadAvatar(file, user.id);
    return users.save(user);
  }

  @Transactional
  public Map<String, Object> forgotPassword(AuthDtos.EmailOnly req) {
    users.findByEmail(req.email().trim().toLowerCase()).ifPresent(user -> {
      String otp = otp();
      user.passwordResetToken = otp;
      user.passwordResetExpiresAt = Instant.now().plus(OTP_TTL);
      users.save(user);
      logOtp(user.email, otp, "reset");
      email.sendOtp(user, otp, "reset");
    });
    return Map.of("message", "If that email is registered, a reset code has been sent.");
  }

  @Transactional
  public Map<String, Object> resetPassword(AuthDtos.ResetPassword req) {
    User user = users.findByEmail(req.email().trim().toLowerCase()).orElse(null);
    if (user == null || user.passwordResetToken == null || !user.passwordResetToken.equals(req.otp().trim())
        || user.passwordResetExpiresAt == null || Instant.now().isAfter(user.passwordResetExpiresAt)) {
      throw ApiException.badRequest("Reset code is invalid or has expired.");
    }
    user.passwordHash = encoder.encode(req.password());
    user.passwordResetToken = null;
    user.passwordResetExpiresAt = null;
    user.loginAttempts = 0;
    user.lockedUntil = null;
    users.save(user);
    return Map.of("message", "Password updated successfully.");
  }

  @Transactional
  public void updateFcmToken(User current, AuthDtos.FcmToken req) {
    User user = users.findById(current.id).orElseThrow();
    user.fcmToken = req.token();
    if ("mobile".equals(req.platform())) user.fcmTokenMobile = req.token();
    if ("web".equals(req.platform())) user.fcmTokenWeb = req.token();
    users.save(user);
  }

  @Transactional
  public Map<String, Object> updateNotificationPrefs(User current, Map<String, Object> prefs) {
    User user = users.findById(current.id).orElseThrow();
    user.notificationPrefs = new LinkedHashMap<>(prefs);
    users.save(user);
    return Map.of("prefs", user.notificationPrefs);
  }

  private void issueVerifyOtp(User user) {
    String otp = otp();
    user.emailOtp = otp;
    user.emailOtpExpiresAt = Instant.now().plus(OTP_TTL);
    users.save(user);
    logOtp(user.email, otp, "verify");
    email.sendOtp(user, otp, "verify");
  }

  private Map<String, Object> session(User user) {
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("token", jwt.sign(user.id, user.role));
    out.put("user", user);
    return out;
  }

  private static Map<String, Object> pending(String email, String message) {
    Map<String, Object> out = new LinkedHashMap<>();
    out.put("requiresVerification", true);
    out.put("email", email);
    out.put("message", message);
    return out;
  }

  private void logOtp(String email, String otp, String purpose) {
    if (!props.isProduction()) log.info("OTP [{}] for {}: {}", purpose, email, otp);
  }

  private static String otp() {
    return String.valueOf(100000 + RANDOM.nextInt(900000));
  }

  private static String blankToNull(String s) {
    return s == null || s.isBlank() ? null : s.trim();
  }
}
