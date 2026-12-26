package com.skr1l.backend.company;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;

class CompanyClaimsTest {

  @Test
  void companyOfShouldReturnTheOnlyOrganization() {
    assertEquals(Optional.of("kfc"), CompanyClaims.companyOf(jwt(List.of("kfc"))));
  }

  @Test
  void companyOfShouldReturnEmptyWithoutToken() {
    assertEquals(Optional.empty(), CompanyClaims.companyOf(null));
  }

  @ParameterizedTest
  @MethodSource("invalidOrganizations")
  void companyOfShouldReturnEmptyForInvalidClaim(Object organizations) {
    assertEquals(Optional.empty(), CompanyClaims.companyOf(jwt(organizations)));
  }

  static Stream<Object> invalidOrganizations() {
    return Stream.of("kfc", List.of(), List.of("kfc", "mcdonalds"), List.of(Map.of("id", "kfc")), List.of(" "));
  }

  private Jwt jwt(Object organizations) {
    return Jwt.withTokenValue("token")
      .header("alg", "RS256")
      .subject("user-id")
      .claim(CompanyClaims.ORGANIZATION_CLAIM, organizations)
      .build();
  }
}
