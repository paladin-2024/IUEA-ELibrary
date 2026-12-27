package app.usomi.chat;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ChatSessionRepository extends JpaRepository<ChatSession, String> {
  Optional<ChatSession> findByUserIdAndBookId(String userId, String bookId);

  @Modifying
  @Query("delete from ChatSession c where c.userId = :userId")
  void deleteByUserId(@Param("userId") String userId);
}
