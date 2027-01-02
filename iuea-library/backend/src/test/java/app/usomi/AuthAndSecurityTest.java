package app.usomi;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import app.usomi.user.User;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;

class AuthAndSecurityTest extends IntegrationTest {

  @Test
  void registerVerifyLoginFlow() throws Exception {
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("name", "Amina", "email", "Amina@Example.com", "password", "password123"))))
        .andExpect(status().isCreated())
        .andExpect(jsonPath("$.requiresVerification").value(true))
        .andExpect(jsonPath("$.email").value("amina@example.com"));

    User u = users.findByEmail("amina@example.com").orElseThrow();
    assertThat(u.emailOtp).matches("\\d{6}");

    // Unverified login re-sends a code instead of a token.
    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("email", "amina@example.com", "password", "password123"))))
        .andExpect(status().isOk()).andExpect(jsonPath("$.requiresVerification").value(true));
    String otp = users.findByEmail("amina@example.com").orElseThrow().emailOtp;

    mvc.perform(post("/api/auth/verify-email").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("email", "amina@example.com", "otp", otp))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.token").isString())
        .andExpect(jsonPath("$.user.email").value("amina@example.com"))
        .andExpect(jsonPath("$.user.isActive").value(true))
        .andExpect(jsonPath("$.user.passwordHash").doesNotExist())
        .andExpect(jsonPath("$.user.emailOtp").doesNotExist());

    var res = mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("email", "AMINA@example.com", "password", "password123"))))
        .andExpect(status().isOk()).andReturn();
    String token = read(res.getResponse().getContentAsString()).get("token").toString();
    mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + token))
        .andExpect(status().isOk()).andExpect(jsonPath("$.name").value("Amina"));
  }

  @Test
  void duplicateVerifiedEmailIsConflict() throws Exception {
    user("taken@example.com", "student");
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("name", "X Y", "email", "taken@example.com", "password", "password123"))))
        .andExpect(status().isConflict()).andExpect(jsonPath("$.message").value("Email already registered."));
  }

  @Test
  void validationErrorsUseZodShape() throws Exception {
    mvc.perform(post("/api/auth/register").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("name", "A", "email", "nope", "password", "short"))))
        .andExpect(status().isBadRequest())
        .andExpect(jsonPath("$.message").value("Validation failed."))
        .andExpect(jsonPath("$.errors.password[0]").value("Password must be at least 8 characters."))
        .andExpect(jsonPath("$.errors.email[0]").value("Invalid email address."));
  }

  @Test
  void lockoutAfterFiveBadPasswords() throws Exception {
    user("lock@example.com", "student");
    for (int i = 1; i <= 4; i++) {
      mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
              .content(body(Map.of("email", "lock@example.com", "password", "wrong"))))
          .andExpect(status().isUnauthorized())
          .andExpect(jsonPath("$.message").value("Invalid credentials. " + (5 - i) + " attempt" + (5 - i != 1 ? "s" : "") + " remaining."));
    }
    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("email", "lock@example.com", "password", "wrong"))))
        .andExpect(status().is(423));
    // Even the right password is refused while locked.
    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("email", "lock@example.com", "password", "password123"))))
        .andExpect(status().is(423)).andExpect(jsonPath("$.message").value(org.hamcrest.Matchers.startsWith("Account temporarily locked")));
  }

  @Test
  void passwordResetFlow() throws Exception {
    user("reset@example.com", "student");
    mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
        .content(body(Map.of("email", "reset@example.com")))).andExpect(status().isOk());
    String otp = users.findByEmail("reset@example.com").orElseThrow().passwordResetToken;
    mvc.perform(post("/api/auth/reset-password").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("email", "reset@example.com", "otp", otp, "password", "newpassword1"))))
        .andExpect(status().isOk());
    mvc.perform(post("/api/auth/login").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("email", "reset@example.com", "password", "newpassword1"))))
        .andExpect(status().isOk()).andExpect(jsonPath("$.token").isString());
  }

  @Test
  void unknownEmailForgotPasswordDoesNotLeak() throws Exception {
    mvc.perform(post("/api/auth/forgot-password").contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("email", "ghost@example.com"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.message").value("If that email is registered, a reset code has been sent."));
  }

  @Test
  void authErrorsMatchExpressMessages() throws Exception {
    mvc.perform(get("/api/auth/me")).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("No token provided."));
    mvc.perform(get("/api/auth/me").header("Authorization", "Bearer garbage")).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("Invalid or expired token."));
    User u = user("gone@example.com", "student");
    String t = token(u);
    u.isActive = false;
    users.save(u);
    mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + t)).andExpect(status().isUnauthorized())
        .andExpect(jsonPath("$.message").value("User not found or inactive."));
  }

  @Test
  void tokensIssuedByExpressStillWork() throws Exception {
    // Signed by the Node jsonwebtoken package with the same secret (expires 2036).
    String legacy = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.eyJpZCI6ImxlZ2FjeS11c2VyIiwicm9sZSI6InN0dWRlbnQiLCJpYXQiOjE3OTgzODE0NjcsImV4cCI6MjExMzc0MTQ2N30.sarmXsIJ25rMKP8VNyRwut7UuvVEdl2yIt9DVF87Yg4";
    jdbc.update("insert into \"User\" (id, name, email, \"updatedAt\") values ('legacy-user', 'Legacy', 'legacy@example.com', now())");
    mvc.perform(get("/api/auth/me").header("Authorization", "Bearer " + legacy))
        .andExpect(status().isOk()).andExpect(jsonPath("$.id").value("legacy-user"));
  }

  @Test
  void bcryptjsHashesStillVerify() {
    assertThat(encoder.matches("password123", "$2a$12$IQd6/r9YXoyPYgptF1vIF.WQVsMVSielimcw5cut1d8eoeAq3/iOi")).isTrue();
  }

  @Test
  void updateMeOnlyChangesSentFields() throws Exception {
    User u = user("me@example.com", "student");
    mvc.perform(auth(put("/api/auth/me"), u).contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("readingGoal", 30, "role", "admin"))))
        .andExpect(status().isOk())
        .andExpect(jsonPath("$.readingGoal").value(30))
        .andExpect(jsonPath("$.role").value("student"));
    mvc.perform(auth(put("/api/auth/me"), u).contentType(MediaType.APPLICATION_JSON).content("{}"))
        .andExpect(status().isBadRequest());
  }

  @Test
  void adminRoutesRequireAdmin() throws Exception {
    User student = user("s@example.com", "student");
    User admin = user("a@example.com", "admin");
    mvc.perform(auth(get("/api/admin/stats"), student)).andExpect(status().isForbidden())
        .andExpect(jsonPath("$.message").value("Admin access required."));
    mvc.perform(auth(get("/api/admin/stats"), admin)).andExpect(status().isOk())
        .andExpect(jsonPath("$.stats.users").value(2));
    mvc.perform(auth(get("/api/borrowing/stats"), student)).andExpect(status().isForbidden());
  }

  @Test
  void notificationPrefsRoundTrip() throws Exception {
    User u = user("prefs@example.com", "student");
    mvc.perform(auth(patch("/api/profile/notification-prefs"), u).contentType(MediaType.APPLICATION_JSON)
            .content(body(Map.of("prefs", Map.of("weeklyDigest", false)))))
        .andExpect(status().isOk()).andExpect(jsonPath("$.prefs.weeklyDigest").value(false));
    mvc.perform(auth(get("/api/profile/notification-prefs"), u))
        .andExpect(jsonPath("$.prefs.weeklyDigest").value(false));
  }

  @Test
  void healthAndUnknownRoute() throws Exception {
    mvc.perform(get("/health")).andExpect(status().isOk()).andExpect(jsonPath("$.app").value("Usomi API"));
    User u = user("x@example.com", "student");
    mvc.perform(auth(get("/api/nope"), u)).andExpect(status().isNotFound())
        .andExpect(jsonPath("$.message").value("Route not found."));
  }
}
