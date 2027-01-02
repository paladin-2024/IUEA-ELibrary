package app.usomi.library;

import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface CollectionRepository extends JpaRepository<Collection, String> {
  List<Collection> findByUserIdOrderByUpdatedAtDesc(String userId);

  Optional<Collection> findByIdAndUserId(String id, String userId);

  @Modifying
  @Query("delete from Collection c where c.userId = :userId")
  void deleteByUserId(@Param("userId") String userId);
}
