package app.usomi.security;

import app.usomi.config.AppProperties;
import jakarta.servlet.http.HttpServletResponse;
import java.util.List;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configurers.AbstractHttpConfigurer;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

@Configuration
public class SecurityConfig {

  @Bean
  SecurityFilterChain filterChain(HttpSecurity http, AuthFilter authFilter, AppProperties props) throws Exception {
    http
        .csrf(AbstractHttpConfigurer::disable)
        .httpBasic(AbstractHttpConfigurer::disable)
        .formLogin(AbstractHttpConfigurer::disable)
        .logout(AbstractHttpConfigurer::disable)
        .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
        .cors(c -> c.configurationSource(cors(props)))
        .authorizeHttpRequests(a -> a
            .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()
            .requestMatchers("/health", "/uploads/**", "/error").permitAll()
            .requestMatchers(HttpMethod.POST, "/api/auth/register", "/api/auth/verify-email", "/api/auth/resend-otp",
                "/api/auth/login", "/api/auth/google", "/api/auth/forgot-password", "/api/auth/reset-password").permitAll()
            .requestMatchers(HttpMethod.GET, "/api/books/continue").authenticated()
            .requestMatchers(HttpMethod.GET, "/api/books", "/api/books/featured", "/api/books/search",
                "/api/books/*", "/api/books/*/similar", "/api/books/*/file").permitAll()
            .requestMatchers(HttpMethod.POST, "/api/books/resolve").permitAll()
            .requestMatchers("/api/podcasts/subscriptions", "/api/podcasts/subscribe/**").authenticated()
            .requestMatchers(HttpMethod.GET, "/api/podcasts", "/api/podcasts/category/*", "/api/podcasts/*").permitAll()
            .requestMatchers(HttpMethod.POST, "/api/podcasts/*/play").permitAll()
            .requestMatchers("/api/admin/**").hasRole("ADMIN")
            .requestMatchers(HttpMethod.GET, "/api/borrowing", "/api/borrowing/stats").hasRole("ADMIN")
            .requestMatchers(HttpMethod.PATCH, "/api/borrowing/*").hasRole("ADMIN")
            .anyRequest().authenticated())
        .exceptionHandling(e -> e
            .authenticationEntryPoint((req, res, ex) -> {
              Object msg = req.getAttribute(AuthFilter.ERROR_ATTR);
              write(res, 401, msg != null ? msg.toString() : "No token provided.");
            })
            .accessDeniedHandler((req, res, ex) -> write(res, 403, "Admin access required.")))
        .addFilterBefore(authFilter, UsernamePasswordAuthenticationFilter.class)
        .addFilterAfter(new RateLimitFilter(props.rateLimit()), AnonymousAuthenticationFilter.class);
    return http.build();
  }

  /** AuthFilter is a bean; keep Boot from also mounting it outside the security chain. */
  @Bean
  org.springframework.boot.web.servlet.FilterRegistrationBean<AuthFilter> authFilterRegistration(AuthFilter f) {
    var reg = new org.springframework.boot.web.servlet.FilterRegistrationBean<>(f);
    reg.setEnabled(false);
    return reg;
  }

  @Bean
  PasswordEncoder passwordEncoder() {
    // Cost 12 matches bcrypt.hash(password, 12); $2a/$2b hashes from bcryptjs verify unchanged.
    return new BCryptPasswordEncoder(12);
  }

  private static CorsConfigurationSource cors(AppProperties props) {
    CorsConfiguration c = new CorsConfiguration();
    if (props.isProduction() && !props.corsOriginList().isEmpty()) {
      c.setAllowedOrigins(props.corsOriginList());
    } else {
      c.setAllowedOriginPatterns(List.of("*")); // emulator + physical devices in development
    }
    c.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
    c.setAllowedHeaders(List.of("*"));
    c.setAllowCredentials(true);
    UrlBasedCorsConfigurationSource src = new UrlBasedCorsConfigurationSource();
    src.registerCorsConfiguration("/**", c);
    return src;
  }

  private static void write(HttpServletResponse res, int status, String message) throws java.io.IOException {
    res.setStatus(status);
    res.setContentType("application/json");
    res.getWriter().write("{\"message\":\"" + message + "\"}");
  }
}
