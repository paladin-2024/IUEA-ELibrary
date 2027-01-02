package app.usomi.book;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface BookRepository extends JpaRepository<Book, String> {
  Optional<Book> findByGutenbergId(Integer gutenbergId);

  Optional<Book> findFirstByArchiveId(String archiveId);

  Optional<Book> findFirstByFileUrl(String fileUrl);

  Optional<Book> findFirstByIsbn(String isbn);

  long countByIsActiveTrue();

  List<Book> findByGutenbergIdIn(Collection<Integer> ids);

  List<Book> findByArchiveIdIn(Collection<String> ids);

  @Query(value = """
      select * from "Book"
      where id <> :id and "isActive" = true and (category = :category or author = :author)
      limit 6""", nativeQuery = true)
  List<Book> findSimilar(@Param("id") String id, @Param("category") String category, @Param("author") String author);

  @Query(value = """
      select * from "Book"
      where lower(title) = lower(:title) and author ilike concat('%', :author, '%')
      limit 1""", nativeQuery = true)
  Optional<Book> findByTitleAndAuthorLike(@Param("title") String title, @Param("author") String author);
}
