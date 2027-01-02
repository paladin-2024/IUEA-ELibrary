package app.usomi.common;

import java.security.SecureRandom;
import java.util.concurrent.atomic.AtomicInteger;

/** cuid-style ids (lowercase, starts with 'c', ~25 chars) so new rows look like the Prisma-created ones. */
public final class Ids {
  private static final SecureRandom RANDOM = new SecureRandom();
  private static final AtomicInteger COUNTER = new AtomicInteger(RANDOM.nextInt(1 << 20));

  private Ids() {}

  public static String cuid() {
    StringBuilder sb = new StringBuilder(25).append('c');
    sb.append(pad(Long.toString(System.currentTimeMillis(), 36), 8));
    sb.append(pad(Integer.toString(COUNTER.getAndIncrement() & 0xFFFFF, 36), 4));
    while (sb.length() < 25) sb.append(Character.forDigit(RANDOM.nextInt(36), 36));
    return sb.toString();
  }

  private static String pad(String s, int len) {
    if (s.length() >= len) return s.substring(s.length() - len);
    return "0".repeat(len - s.length()) + s;
  }
}
