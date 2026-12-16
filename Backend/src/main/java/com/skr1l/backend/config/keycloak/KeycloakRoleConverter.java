package com.skr1l.backend.config.keycloak;

import com.skr1l.backend.company.CompanyClaims;
import com.skr1l.backend.user.enums.UserRole;
import org.springframework.core.convert.converter.Converter;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;

import java.util.Arrays;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

public class KeycloakRoleConverter implements Converter<Jwt, Collection<GrantedAuthority>> {

  private static final Set<String> KNOWN_ROLES = Arrays.stream(UserRole.values())
    .map(Enum::name)
    .collect(Collectors.toUnmodifiableSet());

  @Override
  public Collection<GrantedAuthority> convert(Jwt jwt) {
    if (CompanyClaims.companyOf(jwt).isEmpty()) {
      return List.of();
    }

    Object realmAccess = jwt.getClaim("realm_access");
    if (!(realmAccess instanceof Map<?, ?> access) || !(access.get("roles") instanceof Collection<?> roles)) {
      return List.of();
    }

    return roles.stream()
      .map(String::valueOf)
      .filter(KNOWN_ROLES::contains)
      .<GrantedAuthority>map(role -> new SimpleGrantedAuthority("ROLE_" + role))
      .toList();
  }
}
