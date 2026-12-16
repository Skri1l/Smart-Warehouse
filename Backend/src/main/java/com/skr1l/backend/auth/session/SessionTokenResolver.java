package com.skr1l.backend.auth.session;

import jakarta.servlet.http.HttpServletRequest;
import org.springframework.security.oauth2.server.resource.web.BearerTokenResolver;
import org.springframework.security.oauth2.server.resource.web.DefaultBearerTokenResolver;

import java.util.Set;

/**
 * Finds the access token in the {@code Authorization: Bearer} header (API clients, devices,
 * Planning) or, failing that, in the web UI's session cookie.
 *
 * <p>The cookie is ignored on the public sign-in endpoints: an expired cookie must not turn
 * a new sign-in into a 401.
 */
public class SessionTokenResolver implements BearerTokenResolver {

  private static final Set<String> PUBLIC_AUTH_PATHS = Set.of("/auth/login", "/auth/register", "/auth/logout");

  private final DefaultBearerTokenResolver headerResolver = new DefaultBearerTokenResolver();

  @Override
  public String resolve(HttpServletRequest request) {
    String fromHeader = headerResolver.resolve(request);
    if (fromHeader != null) {
      return fromHeader;
    }
    String path = request.getRequestURI().substring(request.getContextPath().length());
    if (PUBLIC_AUTH_PATHS.contains(path)) {
      return null;
    }
    return SessionCookie.read(request).orElse(null);
  }
}
