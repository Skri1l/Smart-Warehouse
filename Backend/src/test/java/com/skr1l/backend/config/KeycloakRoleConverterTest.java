package com.skr1l.backend.config;

import com.skr1l.backend.config.keycloak.KeycloakRoleConverter;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.time.Instant;
import java.util.List;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class KeycloakRoleConverterTest {

  private final KeycloakRoleConverter converter = new KeycloakRoleConverter();

  @Test
  void shouldMapKnownRealmRolesToSpringRoles() {
    Jwt jwt = jwt(Map.of("roles", List.of("MANAGER", "offline_access", "default-roles-smart-warehouse")));

    List<String> authorities = converter.convert(jwt).stream().map(GrantedAuthority::getAuthority).toList();

    assertEquals(List.of("ROLE_MANAGER"), authorities);
  }

  @Test
  void shouldReturnNoAuthoritiesWithoutRealmAccess() {
    Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("s")
      .claim("organization", List.of("kfc"))
      .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();

    assertTrue(converter.convert(jwt).isEmpty());
  }

  @Test
  void shouldReturnNoAuthoritiesForUserOutsideAnyCompany() {
    Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("s")
      .claim("realm_access", Map.of("roles", List.of("ADMIN")))
      .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();

    assertTrue(converter.convert(jwt).isEmpty());
  }

  @Test
  void shouldReturnNoAuthoritiesForUserInSeveralCompanies() {
    Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("s")
      .claim("realm_access", Map.of("roles", List.of("ADMIN")))
      .claim("organization", List.of("kfc", "mcdonalds"))
      .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();

    assertTrue(converter.convert(jwt).isEmpty());
  }

  private Jwt jwt(Map<String, Object> realmAccess) {
    return Jwt.withTokenValue("t").header("alg", "RS256").subject("s")
      .claim("realm_access", realmAccess)
      .claim("organization", List.of("kfc"))
      .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
  }

  @Test
  void shouldReturnNoAuthoritiesWhenRolesAreNotAList() {
    assertTrue(converter.convert(jwt(Map.of("roles", "ADMIN"))).isEmpty());
    assertTrue(converter.convert(jwt(Map.of("other", "value"))).isEmpty());
  }
}
