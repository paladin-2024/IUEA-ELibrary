package app.usomi.common;

import java.util.ArrayList;
import java.util.Collection;
import java.util.List;

public final class Strings {
  private Strings() {}

  public static boolean blank(String s) {
    return s == null || s.isBlank();
  }

  public static String orDefault(String s, String fallback) {
    return blank(s) ? fallback : s;
  }

  /** Accepts a JSON array or a comma-separated string (the Zod strArray rule). */
  public static List<String> toList(Object v) {
    List<String> out = new ArrayList<>();
    if (v == null) return out;
    if (v instanceof Collection<?> c) {
      for (Object o : c) if (o != null && !o.toString().isBlank()) out.add(o.toString().trim());
    } else {
      for (String s : v.toString().split(",")) if (!s.isBlank()) out.add(s.trim());
    }
    return out;
  }

  public static Integer toInt(Object v) {
    if (v == null) return null;
    if (v instanceof Number n) return n.intValue();
    String s = v.toString().trim();
    if (s.isEmpty()) return null;
    try {
      return (int) Double.parseDouble(s);
    } catch (NumberFormatException e) {
      return null;
    }
  }

  public static Double toDouble(Object v) {
    if (v == null) return null;
    if (v instanceof Number n) return n.doubleValue();
    try {
      return Double.parseDouble(v.toString().trim());
    } catch (NumberFormatException e) {
      return null;
    }
  }

  public static String str(Object v) {
    return v == null ? null : v.toString();
  }
}
