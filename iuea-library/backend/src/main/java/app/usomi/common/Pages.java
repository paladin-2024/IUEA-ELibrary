package app.usomi.common;

/** Page/limit parsing with the Express defaults, clamped so one request can't pull the whole table. */
public record Pages(int page, int limit) {
  public static Pages of(String page, String limit, int defaultLimit, int maxLimit) {
    int p = Math.max(1, parse(page, 1));
    int l = Math.min(maxLimit, Math.max(1, parse(limit, defaultLimit)));
    return new Pages(p, l);
  }

  public int offset() {
    return (page - 1) * limit;
  }

  public int pages(long total) {
    return (int) Math.ceil(total / (double) limit);
  }

  private static int parse(String s, int fallback) {
    if (s == null || s.isBlank()) return fallback;
    try {
      return (int) Double.parseDouble(s.trim());
    } catch (NumberFormatException e) {
      return fallback;
    }
  }
}
