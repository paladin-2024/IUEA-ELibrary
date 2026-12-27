package app.usomi.podcast;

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
@Table(name = "Podcast")
public class Podcast {
  @Id public String id;
  public String title;
  public String description;
  public String hostName;
  public String coverUrl;
  public String rssUrl;
  public String category;
  public String language = "English";
  public int subscriberCount = 0;
  public int playCount = 0;

  @JdbcTypeCode(SqlTypes.ARRAY)
  public List<String> subscribers = new ArrayList<>();

  @JdbcTypeCode(SqlTypes.JSON)
  public List<Map<String, Object>> episodes = new ArrayList<>();

  public Instant lastFetched;
  public boolean isActive = true;

  public boolean getIsActive() { return isActive; }

  @CreationTimestamp
  @Column(updatable = false)
  public Instant createdAt;

  @UpdateTimestamp public Instant updatedAt;

  @PrePersist
  void prePersist() {
    if (id == null) id = Ids.cuid();
  }
}
