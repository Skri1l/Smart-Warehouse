package com.skr1l.backend.company;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

class CompanyContextTest {

  private final CompanyContext context = new CompanyContext();

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void shouldReturnCompanyAndUserFromToken() {
    authenticate(List.of("kfc"));

    assertEquals("kfc", context.currentCompany());
    assertEquals("user-id", context.currentUserId());
  }

  @Test
  void currentCompanyShouldDenyUserOutsideAnyCompany() {
    authenticate(List.of());

    assertThrows(AccessDeniedException.class, context::currentCompany);
  }

  @Test
  void shouldDenyRequestWithoutAuthentication() {
    assertThrows(AccessDeniedException.class, context::currentCompany);
    assertThrows(AccessDeniedException.class, context::currentUserId);
  }

  @Test
  void shouldDenyNonJwtAuthentication() {
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("user", "pw"));

    assertThrows(AccessDeniedException.class, context::currentUserId);
  }

  private void authenticate(List<String> organizations) {
    Jwt jwt = Jwt.withTokenValue("token").header("alg", "RS256").subject("user-id")
      .claim("organization", organizations).build();
    SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
  }
}
