package app.usomi.audio;

import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AudioCacheRepository extends JpaRepository<AudioCache, String> {
  Optional<AudioCache> findFirstByTextHash(String textHash);
}
