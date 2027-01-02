package app.usomi.audio;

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
@Table(name = "AudioCache")
public class AudioCache {
  @Id public String id;
  public String bookId;
  public String textHash;
  public Integer chapterIndex;
  public String language;
  public String voiceLang;
  public String audioUrl;
  public String fileKey;
  public Integer durationSeconds;
  @CreationTimestamp public Instant generatedAt;
  public Instant expiresAt;

  @CreationTimestamp
  @Column(updatable = false)
  public Instant createdAt;

  @UpdateTimestamp public Instant updatedAt;

  @PrePersist
  void prePersist() {
    if (id == null) id = Ids.cuid();
  }
}
