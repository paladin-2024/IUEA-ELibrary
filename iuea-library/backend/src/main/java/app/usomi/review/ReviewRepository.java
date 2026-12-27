package app.usomi.review;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ReviewRepository extends JpaRepository<Review, String> {
  Optional<Review> findByUserIdAndBookId(String userId, String bookId);

  Optional<Review> findByIdAndBookId(String id, String bookId);

  long countByBookId(String bookId);

  List<Review> findByBookId(String bookId, Pageable page);

  @Query(value = """
      select * from "Review" where "bookId" = :bookId
      order by coalesce(array_length("helpfulVotes", 1), 0) desc, "createdAt" desc
      offset :offset limit :limit""", nativeQuery = true)
  List<Review> findMostHelpful(@Param("bookId") String bookId, @Param("offset") int offset, @Param("limit") int limit);

  @Query("select r.rating, count(r) from Review r where r.bookId = :bookId group by r.rating")
  List<Object[]> ratingBreakdown(@Param("bookId") String bookId);

  @Query("select avg(r.rating), count(r) from Review r where r.bookId = :bookId")
  List<Object[]> aggregate(@Param("bookId") String bookId);

  @Modifying
  @Query("delete from Review r where r.bookId = :bookId and (:userId is null or r.userId = :userId)")
  int deleteForBook(@Param("bookId") String bookId, @Param("userId") String userId);

  @Modifying
  @Query("delete from Review r where r.userId = :userId")
  void deleteByUserId(@Param("userId") String userId);
}
