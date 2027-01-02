package app.usomi.borrow;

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
@Table(name = "BorrowRequest")
public class BorrowRequest {
  @Id public String id;
  public String userId;
  public String bookId;
  public String bookTitle;
  public String bookAuthor;
  public String bookCoverUrl;
  public String shelfLocation;
  public String status = "pending";
  public Instant approvedAt;
  public Instant dueDate;
  public Instant returnedAt;
  public String adminNotes;
  public boolean renewalRequested = false;
  public int renewalCount = 0;

  @CreationTimestamp
  @Column(updatable = false)
  public Instant createdAt;

  @UpdateTimestamp public Instant updatedAt;

  @PrePersist
  void prePersist() {
    if (id == null) id = Ids.cuid();
  }
}
