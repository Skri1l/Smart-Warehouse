package com.skr1l.backend.auth;

import com.skr1l.backend.auth.controller.AuthController;
import com.skr1l.backend.auth.dto.LoginRequestDto;
import com.skr1l.backend.auth.dto.RegisterRequestDto;
import com.skr1l.backend.auth.service.AuthService;
import com.skr1l.backend.auth.session.CurrentUserMapper;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthControllerTest {

  private static final Instant NOW = Instant.parse("2026-12-23T10:00:00Z");
  private static final String LOGIN_BODY = "{\"username\":\"worker\",\"password\":\"password\"}";

  private AuthService authService;
  private JwtDecoder jwtDecoder;
  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    authService = mock(AuthService.class);
    jwtDecoder = mock(JwtDecoder.class);
    mockMvc = MockMvcBuilders.standaloneSetup(new AuthController(
      authService, jwtDecoder, new CurrentUserMapper(), Clock.fixed(NOW, ZoneOffset.UTC))).build();
  }

  @Test
  void loginShouldReturnRemainingTokenLifetime() throws Exception {
    when(authService.login(any(LoginRequestDto.class))).thenReturn("token");
    when(jwtDecoder.decode("token")).thenReturn(jwt().expiresAt(NOW.plusSeconds(120)).build());

    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.expiresIn").value(120))
      .andExpect(header().string("Set-Cookie", containsString("Max-Age=120")));
  }

  @Test
  void loginShouldReturnZeroLifetimeWhenTokenHasNoExpiration() throws Exception {
    when(authService.login(any(LoginRequestDto.class))).thenReturn("token");
    when(jwtDecoder.decode("token")).thenReturn(jwt().build());

    mockMvc.perform(post("/auth/login").contentType(MediaType.APPLICATION_JSON).content(LOGIN_BODY))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.expiresIn").value(0))
      .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
  }

  @Test
  void registerShouldReturnCreatedUserId() throws Exception {
    when(authService.register(new RegisterRequestDto("w@example.com", "worker", "password", "kfc")))
      .thenReturn("abc-123");

    mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
        {"email":"w@example.com","username":"worker","password":"password","companyAlias":"kfc"}
        """))
      .andExpect(status().isCreated())
      .andExpect(content().string("abc-123"));
  }

  @Test
  void registerShouldRejectBlankCompany() throws Exception {
    mockMvc.perform(post("/auth/register").contentType(MediaType.APPLICATION_JSON).content("""
        {"email":"w@example.com","username":"worker","password":"password","companyAlias":" "}
        """))
      .andExpect(status().isBadRequest());

    verifyNoInteractions(authService);
  }

  private Jwt.Builder jwt() {
    return Jwt.withTokenValue("token")
      .header("alg", "RS256")
      .subject("user-id")
      .claim("preferred_username", "worker")
      .claim("realm_access", Map.of("roles", List.of("WORKER")))
      .claim("organization", List.of("kfc"));
  }
}
