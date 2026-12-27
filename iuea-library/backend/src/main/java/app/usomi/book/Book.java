package app.usomi.book;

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
@Table(name = "Book")
public class Book {
  @Id public String id;
  public String isbn;
  public String title;
  public String author;
  public String description;
  public String coverUrl;
  public String fileUrl;
  public String fileKey;
  public String archiveId;
  public Integer gutenbergId;
  public String fileFormat;
  public String category = "General";

  @JdbcTypeCode(SqlTypes.ARRAY)
  public List<String> faculty = new ArrayList<>();

  @JdbcTypeCode(SqlTypes.ARRAY)
  public List<String> tags = new ArrayList<>();

  @JdbcTypeCode(SqlTypes.ARRAY)
  public List<String> languages = new ArrayList<>(List.of("English"));

  public Integer publishedYear;
  public Integer pageCount;
  public double rating = 0;
  public int ratingCount = 0;
  public boolean isActive = true;

  @CreationTimestamp
  @Column(updatable = false)
  public Instant createdAt;

  @UpdateTimestamp public Instant updatedAt;

  @PrePersist
  void prePersist() {
    if (id == null) id = Ids.cuid();
  }

  public boolean getIsActive() {
    return isActive;
  }

  /** The book as a mutable JSON map, for endpoints that add fields (progress, signed fileUrl, ...). */
  @JsonIgnore
  public Map<String, Object> toMap() {
    Map<String, Object> m = new LinkedHashMap<>();
    m.put("id", id);
    m.put("isbn", isbn);
    m.put("title", title);
    m.put("author", author);
    m.put("description", description);
    m.put("coverUrl", coverUrl);
    m.put("fileUrl", fileUrl);
    m.put("fileKey", fileKey);
    m.put("archiveId", archiveId);
    m.put("gutenbergId", gutenbergId);
    m.put("fileFormat", fileFormat);
    m.put("category", category);
    m.put("faculty", faculty);
    m.put("tags", tags);
    m.put("languages", languages);
    m.put("publishedYear", publishedYear);
    m.put("pageCount", pageCount);
    m.put("rating", rating);
    m.put("ratingCount", ratingCount);
    m.put("isActive", isActive);
    m.put("createdAt", createdAt);
    m.put("updatedAt", updatedAt);
    return m;
  }

  /** Subset projection used by the shelf endpoints (Prisma "select"). */
  @JsonIgnore
  public Map<String, Object> pick(String... fields) {
    Map<String, Object> all = toMap();
    Map<String, Object> m = new LinkedHashMap<>();
    for (String f : fields) m.put(f, all.get(f));
    return m;
  }
}
