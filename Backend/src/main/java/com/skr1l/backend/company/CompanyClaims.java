package com.skr1l.backend.company;

import org.springframework.security.oauth2.jwt.Jwt;

import java.util.List;
import java.util.Optional;

public final class CompanyClaims {

  public static final String ORGANIZATION_CLAIM = "organization";

  private CompanyClaims() {
  }

  public static Optional<String> companyOf(Jwt jwt) {
    if (jwt == null || !(jwt.getClaims().get(ORGANIZATION_CLAIM) instanceof List<?> organizations)
      || organizations.size() != 1 || !(organizations.getFirst() instanceof String alias) || alias.isBlank()) {
      return Optional.empty();
    }
    return Optional.of(alias);
  }
}
