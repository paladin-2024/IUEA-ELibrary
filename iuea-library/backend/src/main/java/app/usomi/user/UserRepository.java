package app.usomi.user;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface UserRepository extends JpaRepository<User, String> {
  Optional<User> findByEmail(String email);

  List<User> findByIsActiveTrue();

  List<User> findByRoleAndIsActiveTrue(String role);

  List<User> findByFacultyAndIsActiveTrue(String faculty);

  long countByIsActiveTrue();

  List<User> findTop10ByOrderByCreatedAtDesc();

  @Query("""
      select u from User u
      where (:q = '' or lower(u.name) like lower(concat('%', :q, '%')) or lower(u.email) like lower(concat('%', :q, '%')))
        and (:faculty = '' or u.faculty = :faculty)
      order by u.createdAt desc""")
  List<User> search(@Param("q") String q, @Param("faculty") String faculty, Pageable page);

  @Query("""
      select count(u) from User u
      where (:q = '' or lower(u.name) like lower(concat('%', :q, '%')) or lower(u.email) like lower(concat('%', :q, '%')))
        and (:faculty = '' or u.faculty = :faculty)""")
  long countSearch(@Param("q") String q, @Param("faculty") String faculty);

  List<User> findByCreatedAtGreaterThanEqual(Instant since);
}
