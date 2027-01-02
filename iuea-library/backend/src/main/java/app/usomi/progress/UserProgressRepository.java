package app.usomi.progress;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserProgressRepository extends JpaRepository<UserProgress, String> {
  /** Keeps the reading history that the admin charts count. */
  @Modifying
  @Query(value = """
      insert into "ReadingLog" values (:userId, :bookId, date_trunc('hour', now() at time zone 'UTC'))
      on conflict do nothing""", nativeQuery = true)
  void logReading(@Param("userId") String userId, @Param("bookId") String bookId);

  Optional<UserProgress> findByUserIdAndBookId(String userId, String bookId);

  List<UserProgress> findByUserIdAndIsSavedTrueOrderByUpdatedAtDesc(String userId);

  List<UserProgress> findByUserIdAndIsDownloadedTrueOrderByUpdatedAtDesc(String userId);

  List<UserProgress> findByUserId(String userId);

  @Query("select p from UserProgress p where p.userId = :userId order by p.lastReadAt desc nulls last")
  List<UserProgress> findAllForUser(@Param("userId") String userId, Pageable page);

  @Query("""
      select p from UserProgress p
      where p.userId = :userId and p.percentComplete > 0 and p.percentComplete < 100
      order by p.updatedAt desc""")
  List<UserProgress> findInProgress(@Param("userId") String userId, Pageable page);

  long countByUserIdAndIsCompletedTrue(String userId);

  long countByIsCompletedTrue();

  long countByIsDownloadedTrueAndUpdatedAtGreaterThanEqual(Instant since);

  List<UserProgress> findByUserIdAndLastReadAtGreaterThanEqual(String userId, Instant since);

  /** Most recent unfinished book per user that has not been opened since {@code before}. */
  @Query(value = """
      select distinct on (p."userId") p.* from "UserProgress" p
      join "User" u on u.id = p."userId" and u."isActive" = true
      where p."isCompleted" = false and p."lastReadAt" < :before
      order by p."userId", p."lastReadAt" desc""", nativeQuery = true)
  List<UserProgress> findStaleReaders(@Param("before") Instant before);

  @Modifying
  @Query("delete from UserProgress p where p.userId = :userId")
  void deleteByUserId(@Param("userId") String userId);
}
