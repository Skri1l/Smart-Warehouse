package com.skr1l.backend.auth;

import com.skr1l.backend.auth.dto.LoginRequestDto;
import com.skr1l.backend.auth.service.AuthService;
import com.skr1l.backend.auth.session.SessionCookie;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.hamcrest.Matchers.not;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** The web UI's cookie session (ADR-0012) on top of Keycloak tokens. */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthSessionIntegrationTest {

  private static final String LOGIN_BODY = "{\"username\":\"admin\",\"password\":\"admin\"}";

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private JwtDecoder jwtDecoder;

  @MockitoBean
  private AuthService authService;

  @Test
  void loginShouldReturnUserAndSetHttpOnlySessionCookie() throws Exception {
    when(authService.login(any(LoginRequestDto.class))).thenReturn("admin-token");
    when(jwtDecoder.decode("admin-token")).thenReturn(jwt("admin-token", "admin", List.of("WORKER", "ADMIN")));

    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.username").value("admin"))
      .andExpect(jsonPath("$.email").value("admin@example.com"))
      .andExpect(jsonPath("$.role").value("ADMIN"))
      .andExpect(jsonPath("$.id").value("kc-admin"))
      .andExpect(jsonPath("$.accessToken").value("admin-token"))
      .andExpect(jsonPath("$.expiresIn").value(org.hamcrest.Matchers.greaterThan(290)))
      .andExpect(header().string("Set-Cookie", allOf(
        containsString(SessionCookie.NAME + "=admin-token"),
        containsString("HttpOnly"),
        containsString("SameSite=Strict"),
        containsString("Max-Age="),
        not(containsString("Secure")))));
  }

  @Test
  void loginOverHttpsShouldMarkCookieSecure() throws Exception {
    when(authService.login(any(LoginRequestDto.class))).thenReturn("admin-token");
    when(jwtDecoder.decode("admin-token")).thenReturn(jwt("admin-token", "admin", List.of("ADMIN")));

    mockMvc.perform(post("/auth/login").secure(true).contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
      .andExpect(status().isOk())
      .andExpect(header().string("Set-Cookie", containsString("Secure")));
  }

  @Test
  void loginShouldIgnoreAnExpiredSessionCookie() throws Exception {
    when(jwtDecoder.decode("expired-token")).thenThrow(new BadJwtException("expired"));
    when(authService.login(any(LoginRequestDto.class))).thenReturn("new-token");
    when(jwtDecoder.decode("new-token")).thenReturn(jwt("new-token", "admin", List.of("ADMIN")));

    mockMvc.perform(post("/auth/login").cookie(new Cookie(SessionCookie.NAME, "expired-token"))
        .contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
      .andExpect(status().isOk());
  }

  @Test
  void meShouldReturnUserFromSessionCookie() throws Exception {
    when(jwtDecoder.decode("worker-token")).thenReturn(jwt("worker-token", "worker", List.of("WORKER")));

    mockMvc.perform(get("/auth/me").cookie(new Cookie(SessionCookie.NAME, "worker-token")))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.username").value("worker"))
      .andExpect(jsonPath("$.role").value("WORKER"));
  }

  @Test
  void meShouldPickTheHighestRole() throws Exception {
    when(jwtDecoder.decode("manager-token"))
      .thenReturn(jwt("manager-token", "manager", List.of("WORKER", "MANAGER", "offline_access")));

    mockMvc.perform(get("/auth/me").header("Authorization", "Bearer manager-token"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.role").value("MANAGER"));
  }

  @Test
  void loginWithoutAnAppRoleShouldBeForbidden() throws Exception {
    when(authService.login(any(LoginRequestDto.class))).thenReturn("plain-token");
    when(jwtDecoder.decode("plain-token"))
      .thenReturn(jwt("plain-token", "newcomer", List.of("default-roles-smart-warehouse", "offline_access")));

    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
      .andExpect(status().isForbidden());
  }

  @Test
  void meWithoutAnAppRoleShouldBeForbidden() throws Exception {
    when(jwtDecoder.decode("plain-token"))
      .thenReturn(jwt("plain-token", "newcomer", List.of("default-roles-smart-warehouse", "offline_access")));

    mockMvc.perform(get("/auth/me").cookie(new Cookie(SessionCookie.NAME, "plain-token")))
      .andExpect(status().isForbidden());
  }

  @Test
  void meShouldRejectAnonymousUser() throws Exception {
    mockMvc.perform(get("/auth/me"))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void sessionCookieShouldAuthenticateApiRequests() throws Exception {
    when(jwtDecoder.decode("worker-token")).thenReturn(jwt("worker-token", "worker", List.of("WORKER")));

    mockMvc.perform(get("/warehouses").cookie(new Cookie(SessionCookie.NAME, "worker-token")))
      .andExpect(status().isOk());
  }

  @Test
  void invalidSessionCookieShouldBeRejected() throws Exception {
    when(jwtDecoder.decode("forged")).thenThrow(new BadJwtException("bad"));

    mockMvc.perform(get("/warehouses").cookie(new Cookie(SessionCookie.NAME, "forged")))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void logoutShouldClearTheCookieEvenWithoutSession() throws Exception {
    mockMvc.perform(post("/auth/logout"))
      .andExpect(status().isNoContent())
      .andExpect(header().string("Set-Cookie", allOf(
        containsString(SessionCookie.NAME + "="),
        containsString("Max-Age=0"))));
  }

  private Jwt jwt(String value, String username, List<String> roles) {
    return Jwt.withTokenValue(value)
      .header("alg", "RS256")
      .subject("kc-" + username)
      .claim("preferred_username", username)
      .claim("email", username + "@example.com")
      .claim("realm_access", Map.of("roles", roles))
      .claim("organization", List.of("demo"))
      .issuedAt(Instant.now())
      .expiresAt(Instant.now().plusSeconds(300))
      .build();
  }
}
