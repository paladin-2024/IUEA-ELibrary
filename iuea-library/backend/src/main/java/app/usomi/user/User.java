package app.usomi.user;

import app.usomi.common.Ids;
import com.fasterxml.jackson.annotation.JsonIgnore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "User")
public class User {
  @Id public String id;
  public String name;
  public String email;
  @JsonIgnore public String passwordHash;
  public String studentId;
  public String faculty;
  public String role = "student";

  @JdbcTypeCode(SqlTypes.ARRAY)
  public List<String> preferredLanguages = new ArrayList<>();

  public String avatar;
  public int readingGoal = 20;
  public String fcmToken;
  public String fcmTokenMobile;
  public String fcmTokenWeb;
  public boolean isActive = true;
  public boolean emailVerified = false;
  @JsonIgnore public String emailOtp;
  @JsonIgnore public Instant emailOtpExpiresAt;
  @JsonIgnore public int loginAttempts = 0;
  @JsonIgnore public Instant lockedUntil;
  @JsonIgnore public String passwordResetToken;
  @JsonIgnore public Instant passwordResetExpiresAt;

  @JdbcTypeCode(SqlTypes.JSON)
  public Map<String, Object> notificationPrefs = new LinkedHashMap<>();

  @JdbcTypeCode(SqlTypes.JSON)
  public Map<String, Object> readingPrefs = new LinkedHashMap<>();

  public int currentStreak = 0;
  public int longestStreak = 0;
  public Instant lastReadDate;
  public int totalXp = 0;

  @JdbcTypeCode(SqlTypes.ARRAY)
  public List<String> badges = new ArrayList<>();

  public int totalReadingMinutes = 0;

  @CreationTimestamp
  @Column(updatable = false)
  public Instant createdAt;

  @UpdateTimestamp public Instant updatedAt;

  @PrePersist
  void prePersist() {
    if (id == null) id = Ids.cuid();
  }

  // Jackson would otherwise expose these as "active"; keep Prisma's field name.
  public boolean getIsActive() {
    return isActive;
  }

  @JsonIgnore
  public boolean isAdmin() {
    return "admin".equals(role);
  }
}
