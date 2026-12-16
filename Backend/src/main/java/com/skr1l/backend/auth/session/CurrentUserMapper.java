package com.skr1l.backend.auth.session;

import com.skr1l.backend.auth.dto.CurrentUserDto;
import com.skr1l.backend.config.keycloak.KeycloakRoleConverter;
import com.skr1l.backend.user.enums.UserRole;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

/** Builds the UI's view of the user from a validated Keycloak access token. */
@Component
public class CurrentUserMapper {

  /**
   * Highest role first: a user with several roles is shown with the strongest one. A user with
   * none of them (or outside a company) is refused: it waits for the company admin to assign a role.
   */
  private static final List<UserRole> ROLE_PRIORITY = List.of(UserRole.ADMIN, UserRole.MANAGER, UserRole.WORKER);

  private final KeycloakRoleConverter roleConverter = new KeycloakRoleConverter();

  public CurrentUserDto from(Jwt jwt) {
    Set<String> authorities = roleConverter.convert(jwt).stream()
      .map(GrantedAuthority::getAuthority)
      .collect(Collectors.toSet());
    UserRole role = ROLE_PRIORITY.stream()
      .filter(candidate -> authorities.contains("ROLE_" + candidate.name()))
      .findFirst()
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.FORBIDDEN,
        "User has no role yet: ask the company admin to assign one"));

    return new CurrentUserDto(
      jwt.getSubject(),
      jwt.getClaimAsString("preferred_username"),
      jwt.getClaimAsString("email"),
      role);
  }
}
