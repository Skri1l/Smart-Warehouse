package com.skr1l.backend.auth.dto;

import com.skr1l.backend.user.enums.UserRole;

/**
 * The signed-in user as the web UI sees it (ADR-0012).
 *
 * @param id       Keycloak user id (the token's {@code sub})
 * @param username Keycloak {@code preferred_username}
 * @param email    e-mail from the token, {@code null} when Keycloak sends none
 * @param role     the user's highest realm role: ADMIN, then MANAGER, then WORKER
 */
public record CurrentUserDto(
  String id,
  String username,
  String email,
  UserRole role
) {
}
