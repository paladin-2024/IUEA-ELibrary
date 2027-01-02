package app.usomi.security;

import app.usomi.user.User;
import app.usomi.user.UserRepository;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.filter.OncePerRequestFilter;

/** Port of middleware/authGuard.js: Bearer JWT, then load the user and reject inactive accounts. */
@Component
public class AuthFilter extends OncePerRequestFilter {
  public static final String ERROR_ATTR = "usomi.authError";

  private final JwtService jwt;
  private final UserRepository users;

  public AuthFilter(JwtService jwt, UserRepository users) {
    this.jwt = jwt;
    this.users = users;
  }

  @Override
  protected void doFilterInternal(HttpServletRequest req, HttpServletResponse res, FilterChain chain)
      throws ServletException, IOException {
    String header = req.getHeader("Authorization");
    if (header != null && header.startsWith("Bearer ")) {
      JwtService.Claims claims = jwt.verify(header.substring(7).trim());
      if (claims == null) {
        req.setAttribute(ERROR_ATTR, "Invalid or expired token.");
      } else {
        User user = users.findById(claims.id()).orElse(null);
        if (user == null || !user.isActive) {
          req.setAttribute(ERROR_ATTR, "User not found or inactive.");
        } else {
          var auth = new UsernamePasswordAuthenticationToken(
              user, null, List.of(new SimpleGrantedAuthority("ROLE_" + user.role.toUpperCase())));
          SecurityContextHolder.getContext().setAuthentication(auth);
        }
      }
    }
    chain.doFilter(req, res);
  }
}
