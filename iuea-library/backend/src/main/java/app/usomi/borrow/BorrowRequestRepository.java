package app.usomi.borrow;

import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BorrowRequestRepository extends JpaRepository<BorrowRequest, String> {
  List<BorrowRequest> findByUserIdOrderByCreatedAtDesc(String userId);

  Optional<BorrowRequest> findFirstByUserIdAndBookIdAndStatusIn(String userId, String bookId, Collection<String> statuses);

  Optional<BorrowRequest> findByIdAndUserId(String id, String userId);

  long countByStatus(String status);

  @Query("select b from BorrowRequest b where (:status = '' or b.status = :status) order by b.createdAt desc")
  List<BorrowRequest> adminList(@Param("status") String status, Pageable page);

  @Query("select count(b) from BorrowRequest b where (:status = '' or b.status = :status)")
  long adminCount(@Param("status") String status);

  @Modifying
  @Query("update BorrowRequest b set b.status = 'overdue', b.updatedAt = :now where b.status = 'active' and b.dueDate < :now")
  int markOverdue(@Param("now") Instant now);

  @Modifying
  @Query("update BorrowRequest b set b.status = 'overdue', b.updatedAt = :now where b.userId = :userId and b.status = 'active' and b.dueDate < :now")
  int markOverdueForUser(@Param("userId") String userId, @Param("now") Instant now);

  @Modifying
  @Query("delete from BorrowRequest b where b.userId = :userId")
  void deleteByUserId(@Param("userId") String userId);
}
