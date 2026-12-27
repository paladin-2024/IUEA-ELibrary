package app.usomi.chat;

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
@Table(name = "ChatSession")
public class ChatSession {
  @Id public String id;
  public String userId;
  public String bookId;

  @JdbcTypeCode(SqlTypes.JSON)
  public List<Map<String, Object>> messages = new ArrayList<>();

  public String language = "English";
  public String model = "gemini-1.5-flash";

  @CreationTimestamp
  @Column(updatable = false)
  public Instant createdAt;

  @UpdateTimestamp public Instant updatedAt;

  @PrePersist
  void prePersist() {
    if (id == null) id = Ids.cuid();
  }
}
