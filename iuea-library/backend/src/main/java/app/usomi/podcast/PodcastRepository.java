package app.usomi.podcast;

import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface PodcastRepository extends JpaRepository<Podcast, String> {
  Optional<Podcast> findByRssUrl(String rssUrl);

  List<Podcast> findByIsActiveTrue();

  List<Podcast> findByCategoryAndIsActiveTrueOrderBySubscriberCountDesc(String category);

  @Query("""
      select p from Podcast p
      where p.isActive = true and (:category = '' or p.category = :category) and (:language = '' or p.language = :language)
      order by p.subscriberCount desc, p.createdAt desc""")
  List<Podcast> listActive(@Param("category") String category, @Param("language") String language, Pageable page);

  @Query(value = "select * from \"Podcast\" where \"isActive\" = true and :userId = any(subscribers)", nativeQuery = true)
  List<Podcast> findSubscribed(@Param("userId") String userId);

  @Query("select p from Podcast p where (:q = '' or lower(p.title) like lower(concat('%', :q, '%'))) order by p.createdAt desc")
  List<Podcast> adminSearch(@Param("q") String q, Pageable page);

  @Query("select count(p) from Podcast p where (:q = '' or lower(p.title) like lower(concat('%', :q, '%')))")
  long adminCount(@Param("q") String q);

  @Query("select coalesce(sum(p.playCount), 0) from Podcast p where p.isActive = true")
  long sumPlays();

  @Modifying
  @Query("update Podcast p set p.playCount = p.playCount + 1 where p.id = :id")
  int incrementPlays(@Param("id") String id);
}
