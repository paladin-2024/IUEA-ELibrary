package app.usomi.progress;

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
@Table(name = "UserProgress")
public class UserProgress {
  @Id public String id;
  public String userId;
  public String bookId;
  public int currentPage = 0;
  public String currentCfi;
  public double percentComplete = 0;
  public int currentChapter = 0;

  @JdbcTypeCode(SqlTypes.ARRAY)
  public List<Integer> bookmarks = new ArrayList<>();

  @JdbcTypeCode(SqlTypes.JSON)
  public List<Map<String, Object>> highlights = new ArrayList<>();

  public boolean isSaved = false;
  public boolean isDownloaded = false;
  public String readingLanguage = "English";
  public int totalReadingMinutes = 0;
  public boolean isCompleted = false;
  public Instant lastReadAt;
  public String lastDevice = "web";

  public boolean getIsSaved() { return isSaved; }
  public boolean getIsDownloaded() { return isDownloaded; }
  public boolean getIsCompleted() { return isCompleted; }

  @CreationTimestamp
  @Column(updatable = false)
  public Instant createdAt;

  @UpdateTimestamp public Instant updatedAt;

  @PrePersist
  void prePersist() {
    if (id == null) id = Ids.cuid();
  }
}
