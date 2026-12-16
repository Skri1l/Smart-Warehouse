package com.skr1l.backend.auth.dto;

import com.skr1l.backend.user.enums.UserRole;

/**
 * Answer of {@code POST /auth/login}. The web UI reads the user fields and relies on the
 * HttpOnly session cookie; API clients (Swagger UI, scripts) send {@code accessToken} as a
 * bearer token.
 */
public record LoginResponseDto(
  String accessToken,
  long expiresIn,
  String id,
  String username,
  String email,
  UserRole role
) {

  public static LoginResponseDto of(String accessToken, long expiresIn, CurrentUserDto user) {
    return new LoginResponseDto(accessToken, expiresIn, user.id(), user.username(), user.email(), user.role());
  }
}
