package app.usomi.book;

import jakarta.persistence.EntityManager;
import jakarta.persistence.Query;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Small builder for the filtered "Book" queries (Prisma where-objects in the Express code). */
final class BookQuery {
  private final List<String> where = new ArrayList<>();
  private final Map<String, Object> params = new LinkedHashMap<>();

  BookQuery activeOnly() {
    where.add("\"isActive\" = true");
    return this;
  }

  BookQuery eq(String column, String param, Object value) {
    if (value == null || value.toString().isBlank()) return this;
    where.add("\"" + column + "\" = :" + param);
    params.put(param, value);
    return this;
  }

  /** Postgres array membership, Prisma's {@code { has: value }}. */
  BookQuery has(String column, String param, String value) {
    if (value == null || value.isBlank()) return this;
    where.add(":" + param + " = any(\"" + column + "\")");
    params.put(param, value);
    return this;
  }

  /** Case-insensitive contains over several columns, OR-ed together. */
  BookQuery anyContains(String param, String value, String... columns) {
    if (value == null || value.isBlank()) return this;
    List<String> ors = new ArrayList<>();
    for (String c : columns) ors.add("\"" + c + "\" ilike :" + param);
    where.add("(" + String.join(" or ", ors) + ")");
    params.put(param, "%" + escapeLike(value) + "%");
    return this;
  }

  BookQuery raw(String condition) {
    where.add(condition);
    return this;
  }

  @SuppressWarnings("unchecked")
  List<Book> list(EntityManager em, String orderBy, int offset, int limit) {
    Query q = em.createNativeQuery("select * from \"Book\"" + clause() + " order by " + orderBy
        + " offset " + offset + " limit " + limit, Book.class);
    params.forEach(q::setParameter);
    return q.getResultList();
  }

  long count(EntityManager em) {
    Query q = em.createNativeQuery("select count(*) from \"Book\"" + clause());
    params.forEach(q::setParameter);
    return ((Number) q.getSingleResult()).longValue();
  }

  private String clause() {
    return where.isEmpty() ? "" : " where " + String.join(" and ", where);
  }

  static String escapeLike(String s) {
    return s.replace("\\", "\\\\").replace("%", "\\%").replace("_", "\\_");
  }
}
