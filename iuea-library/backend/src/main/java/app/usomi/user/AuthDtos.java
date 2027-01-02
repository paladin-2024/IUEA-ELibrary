package app.usomi.user;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.Map;

/** Request bodies for /api/auth and /api/profile, with the Zod error messages. */
public final class AuthDtos {
  private AuthDtos() {}

  public record Register(
      @NotNull(message = "Name is required.") @Size(min = 2, message = "Name must be at least 2 characters.") String name,
      @NotNull(message = "Email is required.") @Email(message = "Invalid email address.") String email,
      @NotNull(message = "Password is required.") @Size(min = 8, message = "Password must be at least 8 characters.") String password,
      String studentId,
      String faculty) {}

  public record VerifyEmail(
      @NotNull(message = "Email is required.") @Email(message = "Invalid email address.") String email,
      @NotNull(message = "OTP must be 6 digits.") @Pattern(regexp = "^\\s*\\d{6}\\s*$", message = "OTP must be 6 digits.") String otp) {}

  public record EmailOnly(@NotNull(message = "Email is required.") @Email(message = "Invalid email address.") String email) {}

  public record Login(
      @NotNull(message = "Email is required.") @Email(message = "Invalid email address.") String email,
      @NotNull(message = "Password is required.") @NotBlank(message = "Password is required.") String password) {}

  public record Google(@NotBlank(message = "Google ID token is required.") String idToken) {}

  public record ResetPassword(
      @NotNull(message = "Email is required.") @Email(message = "Invalid email address.") String email,
      @NotNull(message = "OTP must be 6 digits.") @Pattern(regexp = "^\\s*\\d{6}\\s*$", message = "OTP must be 6 digits.") String otp,
      @NotNull(message = "Password is required.") @Size(min = 8, message = "Password must be at least 8 characters.") String password) {}

  public record FcmToken(
      @NotBlank(message = "token is required.") String token,
      @Pattern(regexp = "mobile|web", message = "platform must be mobile or web.") String platform) {}

  public record NotificationPrefs(@NotNull(message = "prefs is required.") Map<String, Object> prefs) {}
}
