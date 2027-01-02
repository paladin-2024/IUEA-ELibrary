package app.usomi.review;

import app.usomi.common.Ids;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.JdbcTypeCode;
import org.hibernate.annotations.UpdateTimestamp;
import org.hibernate.type.SqlTypes;

@Entity
@Table(name = "Review")
public class Review {
  @Id public String id;
  public String userId;
  public String bookId;
  public int rating;
  public String text;
  public boolean isVerified = false;

  @JdbcTypeCode(SqlTypes.ARRAY)
  public List<String> helpfulVotes = new ArrayList<>();

  public boolean getIsVerified() { return isVerified; }

  @CreationTimestamp
  @Column(updatable = false)
  public Instant createdAt;

  @UpdateTimestamp public Instant updatedAt;

  @PrePersist
  void prePersist() {
    if (id == null) id = Ids.cuid();
  }
}
