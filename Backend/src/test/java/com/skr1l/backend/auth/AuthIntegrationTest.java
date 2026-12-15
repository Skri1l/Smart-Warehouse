package com.skr1l.backend.auth;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.security.oauth2.jwt.BadJwtException;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class AuthIntegrationTest {

  @Autowired
  private MockMvc mockMvc;

  @MockitoBean
  private JwtDecoder jwtDecoder;

  @Test
  void protectedEndpointShouldRejectAnonymousUser() throws Exception {
    mockMvc.perform(get("/warehouses"))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void protectedEndpointShouldRejectInvalidToken() throws Exception {
    when(jwtDecoder.decode("invalid-token")).thenThrow(new BadJwtException("bad"));

    mockMvc.perform(get("/warehouses")
        .header("Authorization", "Bearer invalid-token"))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void protectedEndpointShouldAllowAuthenticatedUser() throws Exception {
    when(jwtDecoder.decode("worker-token")).thenReturn(jwt("worker-token", "WORKER"));

    mockMvc.perform(get("/warehouses")
        .header("Authorization", "Bearer worker-token"))
      .andExpect(status().isOk());
  }

  @Test
  void protectedEndpointShouldRejectUserOutsideAnyCompany() throws Exception {
    when(jwtDecoder.decode("no-company-token")).thenReturn(Jwt.withTokenValue("no-company-token")
      .header("alg", "RS256")
      .subject("user-id")
      .claim("realm_access", Map.of("roles", List.of("ADMIN")))
      .issuedAt(Instant.now())
      .expiresAt(Instant.now().plusSeconds(300))
      .build());

    mockMvc.perform(get("/warehouses")
        .header("Authorization", "Bearer no-company-token"))
      .andExpect(status().isForbidden());
  }

  @Test
  void protectedEndpointShouldRejectCompanyMemberWithoutRole() throws Exception {
    when(jwtDecoder.decode("pending-token")).thenReturn(jwt("pending-token", "offline_access"));

    mockMvc.perform(get("/warehouses")
        .header("Authorization", "Bearer pending-token"))
      .andExpect(status().isForbidden());
  }

  @Test
  void companyMembersEndpointShouldRejectManagerRole() throws Exception {
    when(jwtDecoder.decode("manager-token")).thenReturn(jwt("manager-token", "MANAGER"));

    mockMvc.perform(get("/company/members")
        .header("Authorization", "Bearer manager-token"))
      .andExpect(status().isForbidden());
  }

  @Test
  void usersEndpointShouldRejectWorkerRole() throws Exception {
    when(jwtDecoder.decode("worker-token")).thenReturn(jwt("worker-token", "WORKER"));

    mockMvc.perform(get("/users")
        .header("Authorization", "Bearer worker-token"))
      .andExpect(status().isForbidden());
  }

  @Test
  void planningEndpointShouldRejectWorkerRole() throws Exception {
    when(jwtDecoder.decode("worker-token")).thenReturn(jwt("worker-token", "WORKER"));

    mockMvc.perform(get("/planning/snapshot")
        .header("Authorization", "Bearer worker-token"))
      .andExpect(status().isForbidden());
  }

  @Test
  void planningEndpointShouldAcceptManagerRole() throws Exception {
    when(jwtDecoder.decode("manager-token")).thenReturn(jwt("manager-token", "MANAGER"));

    mockMvc.perform(get("/planning/snapshot")
        .header("Authorization", "Bearer manager-token"))
      .andExpect(result -> assertNotEquals(403, result.getResponse().getStatus()))
      .andExpect(result -> assertNotEquals(401, result.getResponse().getStatus()));
  }

  private Jwt jwt(String value, String role) {
    return Jwt.withTokenValue(value)
      .header("alg", "RS256")
      .subject("user-id")
      .claim("preferred_username", "user")
      .claim("realm_access", Map.of("roles", List.of(role)))
      .claim("organization", List.of("mcdonalds"))
      .issuedAt(Instant.now())
      .expiresAt(Instant.now().plusSeconds(300))
      .build();
  }
}
