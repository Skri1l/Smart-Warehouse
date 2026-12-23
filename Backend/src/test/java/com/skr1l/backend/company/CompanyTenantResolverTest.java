package com.skr1l.backend.company;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.NullSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;

import java.time.Instant;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CompanyTenantResolverTest {

  private final CompanyTenantResolver resolver = new CompanyTenantResolver();

  @AfterEach
  void clear() {
    SecurityContextHolder.clearContext();
  }

  @Test
  void shouldResolveCompanyFromToken() {
    authenticate(List.of("kfc"));

    assertEquals("kfc", resolver.resolveCurrentTenantIdentifier());
    assertFalse(resolver.isRoot("kfc"));
  }

  @Test
  void shouldFallBackToNoCompanyWithoutAuthentication() {
    assertEquals(CompanyTenantResolver.NO_COMPANY, resolver.resolveCurrentTenantIdentifier());
  }

  @Test
  void shouldFallBackToNoCompanyForTokenWithoutOrganization() {
    authenticate(List.of());

    assertEquals(CompanyTenantResolver.NO_COMPANY, resolver.resolveCurrentTenantIdentifier());
  }

  @Test
  void shouldFallBackToNoCompanyForTokenWithSeveralOrganizations() {
    authenticate(List.of("kfc", "mcdonalds"));

    assertEquals(CompanyTenantResolver.NO_COMPANY, resolver.resolveCurrentTenantIdentifier());
  }

  @Test
  void shouldFallBackToNoCompanyForNonJwtAuthentication() {
    SecurityContextHolder.getContext().setAuthentication(new UsernamePasswordAuthenticationToken("user", "pw"));

    assertEquals(CompanyTenantResolver.NO_COMPANY, resolver.resolveCurrentTenantIdentifier());
  }

  @Test
  void systemModeShouldBeRootOnlyInsideTheAction() {
    authenticate(List.of("kfc"));

    String inside = CompanyTenantResolver.asSystem(resolver::resolveCurrentTenantIdentifier);

    assertEquals(CompanyTenantResolver.SYSTEM, inside);
    assertTrue(resolver.isRoot(inside));
    assertEquals("kfc", resolver.resolveCurrentTenantIdentifier());
  }

  private void authenticate(List<String> organizations) {
    Jwt jwt = Jwt.withTokenValue("t").header("alg", "RS256").subject("s")
      .claim("organization", organizations)
      .issuedAt(Instant.now()).expiresAt(Instant.now().plusSeconds(60)).build();
    SecurityContextHolder.getContext().setAuthentication(new JwtAuthenticationToken(jwt));
  }

  @Test
  void companyModeShouldOverrideTokenOnlyInsideTheAction() {
    authenticate(List.of("kfc"));

    assertEquals("mcdonalds", CompanyTenantResolver.asCompany("mcdonalds", resolver::resolveCurrentTenantIdentifier));
    assertEquals("kfc", resolver.resolveCurrentTenantIdentifier());
  }

  @Test
  void nestedCompanyModeShouldRestoreOuterCompany() {
    String restored = CompanyTenantResolver.asCompany("kfc", () -> {
      assertEquals("mcdonalds",
        CompanyTenantResolver.asCompany("mcdonalds", resolver::resolveCurrentTenantIdentifier));
      return resolver.resolveCurrentTenantIdentifier();
    });

    assertEquals("kfc", restored);
    assertEquals(CompanyTenantResolver.NO_COMPANY, resolver.resolveCurrentTenantIdentifier());
  }

  @Test
  void companyModeShouldBeClearedAfterFailure() {
    assertThrows(IllegalStateException.class, () -> CompanyTenantResolver.asCompany("kfc", () -> {
      throw new IllegalStateException("failure");
    }));

    assertEquals(CompanyTenantResolver.NO_COMPANY, resolver.resolveCurrentTenantIdentifier());
  }

  @ParameterizedTest
  @NullSource
  @ValueSource(strings = {"", " ", CompanyTenantResolver.SYSTEM, CompanyTenantResolver.NO_COMPANY})
  void companyModeShouldRejectMissingAndReservedCompanies(String company) {
    assertThrows(IllegalArgumentException.class,
      () -> CompanyTenantResolver.asCompany(company, resolver::resolveCurrentTenantIdentifier));
  }

  @Test
  void existingSessionsShouldNotBeValidated() {
    assertFalse(resolver.validateExistingCurrentSessions());
  }
}
