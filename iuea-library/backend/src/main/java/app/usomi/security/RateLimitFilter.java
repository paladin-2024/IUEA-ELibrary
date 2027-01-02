package app.usomi.security;

import app.usomi.config.AppProperties;
import app.usomi.user.User;
import com.github.benmanes.caffeine.cache.Cache;
import com.github.benmanes.caffeine.cache.Caffeine;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.time.Duration;
import java.util.Set;
import java.util.concurrent.atomic.AtomicInteger;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

/**
 * Fixed-window limiter. Unlike the Express express-rate-limit setup (100 req / 15 min per IP for
 * everything), signed-in traffic is keyed by user id so students sharing campus Wi-Fi don't throttle
 * each other.
 */
public class RateLimitFilter extends OncePerRequestFilter {
  private static final Set<String> AUTH_PATHS = Set.of(
      "/api/auth/register", "/api/auth/verify-email", "/api/auth/resend-otp", "/api/auth/login",
      "/api/auth/google", "/api/auth/forgot-password", "/api/auth/reset-password");

  private final AppProperties.RateLimit cfg;
  private final Cache<String, AtomicInteger> fifteen = Caffeine.newBuilder()
      .expireAfterWrite(Duration.ofMinutes(15)).maximumSize(200_000).build();
  private final Cache<String, AtomicInteger> minute = Caffeine.newBuilder()
      .expireAfterWrite(Duration.ofMinutes(1)).maximumSize(200_000).build();

  public RateLimitFilter(AppProperties.RateLimit cfg) {
    this.cfg = cfg;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws ServletException, IOException {
    if (!cfg.enabled() || !req.getRequestURI().startsWith("/api/")) {
      chain.doFilter(req, res);
      return;
    }
    String path = req.getRequestURI();
    String ip = req.getRemoteAddr();
    var auth = SecurityContextHolder.getContext().getAuthentication();
    String who = auth != null && auth.getPrincipal() instanceof User u ? "u:" + u.id : "ip:" + ip;

    if (!take(fifteen, "d|" + who, cfg.defaultPer15min())) {
      reject(res, "Too many requests, please try again later.");
      return;
    }
    if ("POST".equals(req.getMethod()) && AUTH_PATHS.contains(path)
        && !take(fifteen, "a|" + ip + "|" + path, cfg.authPer15min())) {
      reject(res, "Too many login attempts, please try again later.");
      return;
    }
    if ("POST".equals(req.getMethod()) && path.startsWith("/api/chat/")
        && !take(minute, "c|" + who, cfg.chatPerMin())) {
      reject(res, "Too many chat requests, slow down.");
      return;
    }
    chain.doFilter(req, res);
  }

  private static boolean take(Cache<String, AtomicInteger> window, String key, int max) {
    return window.get(key, k -> new AtomicInteger()).incrementAndGet() <= max;
  }

  private static void reject(HttpServletResponse res, String message) throws IOException {
    res.setStatus(429);
    res.setContentType("application/json");
    res.getWriter().write("{\"message\":\"" + message + "\"}");
  }
}
