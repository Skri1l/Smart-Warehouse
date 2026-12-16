package com.skr1l.backend.auth.session;

import jakarta.servlet.http.Cookie;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseCookie;

import java.time.Duration;
import java.util.Arrays;
import java.util.Optional;

/**
 * Session of the web UI (ADR-0012): the Keycloak access token in an HttpOnly cookie, so
 * browser JavaScript never sees it. SameSite=Strict keeps other sites from sending it,
 * which is why CSRF protection stays off. Secure follows the request scheme (behind
 * Caddy via X-Forwarded-Proto), so local plain-HTTP runs keep working.
 */
public final class SessionCookie {

  public static final String NAME = "SW_SESSION";

  private SessionCookie() {
  }

  /** {@code Set-Cookie} header value that starts a session. */
  public static String issue(String token, long maxAgeSeconds, HttpServletRequest request) {
    return build(token, Duration.ofSeconds(maxAgeSeconds), request);
  }

  /** {@code Set-Cookie} header value that ends the session. */
  public static String clear(HttpServletRequest request) {
    return build("", Duration.ZERO, request);
  }

  /** The token from the request's session cookie, if any. */
  public static Optional<String> read(HttpServletRequest request) {
    Cookie[] cookies = request.getCookies();
    if (cookies == null) {
      return Optional.empty();
    }
    return Arrays.stream(cookies)
      .filter(cookie -> NAME.equals(cookie.getName()))
      .map(Cookie::getValue)
      .filter(value -> !value.isBlank())
      .findFirst();
  }

  public static String headerName() {
    return HttpHeaders.SET_COOKIE;
  }

  private static String build(String value, Duration maxAge, HttpServletRequest request) {
    return ResponseCookie.from(NAME, value)
      .httpOnly(true)
      .secure(request.isSecure())
      .sameSite("Strict")
      .path("/")
      .maxAge(maxAge)
      .build()
      .toString();
  }
}
