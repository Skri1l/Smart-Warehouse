package com.skr1l.backend.auth.controller;

import com.skr1l.backend.auth.dto.CurrentUserDto;
import com.skr1l.backend.auth.dto.LoginRequestDto;
import com.skr1l.backend.auth.dto.LoginResponseDto;
import com.skr1l.backend.auth.dto.RegisterRequestDto;
import com.skr1l.backend.auth.service.AuthService;
import com.skr1l.backend.auth.session.CurrentUserMapper;
import com.skr1l.backend.auth.session.SessionCookie;
import com.skr1l.backend.user.dto.UserRequestDTO;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.jwt.JwtDecoder;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;

@Tag(name = "Authentication", description = "Sign-in and self-registration through the identity provider")
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
@SecurityRequirements
public class AuthController {

  private final AuthService authService;
  private final JwtDecoder jwtDecoder;
  private final CurrentUserMapper currentUserMapper;
  private final Clock clock;

  @Operation(summary = "Sign in",
    description = "Returns the user and an access token for `Authorization: Bearer`. Also sets the HttpOnly "
      + "session cookie `SW_SESSION` that the web UI uses instead of the header.")
  @ApiResponse(responseCode = "200", description = "Signed in; `Set-Cookie: SW_SESSION=...`")
  @ApiResponse(responseCode = "400", description = "Username or password is blank")
  @ApiResponse(responseCode = "401", description = "Wrong username or password, or the user is blocked")
  @ApiResponse(responseCode = "503", description = "Identity provider is unavailable")
  @PostMapping("/login")
  public ResponseEntity<LoginResponseDto> login(
    @Valid @RequestBody LoginRequestDto credentials, HttpServletRequest request) {

    String accessToken = authService.login(credentials);
    Jwt jwt = jwtDecoder.decode(accessToken);
    CurrentUserDto user = currentUserMapper.from(jwt);
    // The cookie lives exactly as long as the token inside it.
    Instant expiresAt = jwt.getExpiresAt();
    long expiresIn = expiresAt == null ? 0 : Math.max(0, Duration.between(clock.instant(), expiresAt).toSeconds());
    return ResponseEntity.ok()
      .header(SessionCookie.headerName(), SessionCookie.issue(accessToken, expiresIn, request))
      .body(LoginResponseDto.of(accessToken, expiresIn, user));
  }

  @Operation(summary = "Current user",
    description = "Who is signed in, from the session cookie or the bearer token. The web UI calls it on start.")
  @ApiResponse(responseCode = "200", description = "Signed in")
  @ApiResponse(responseCode = "401", description = "No session, or it has expired")
  @SecurityRequirement(name = "bearerAuth")
  @GetMapping("/me")
  public CurrentUserDto me(@Parameter(hidden = true) @AuthenticationPrincipal Jwt jwt) {
    return currentUserMapper.from(jwt);
  }

  @Operation(summary = "Sign out", description = "Clears the session cookie. Always succeeds.")
  @ApiResponse(responseCode = "204", description = "Signed out")
  @PostMapping("/logout")
  public ResponseEntity<Void> logout(HttpServletRequest request) {
    return ResponseEntity.noContent()
      .header(SessionCookie.headerName(), SessionCookie.clear(request))
      .build();
  }

  @Operation(summary = "Register a new user in a company",
    description = "The user joins the company without a role and gets access after the company admin assigns one")
  @ApiResponse(responseCode = "201", description = "User registered")
  @ApiResponse(responseCode = "400", description = "Invalid request data or unknown company")
  @ApiResponse(responseCode = "409", description = "E-mail or username is already taken")
  @PostMapping("/register")
  public ResponseEntity<String> register(@Valid @RequestBody RegisterRequestDto credentials) {

    return ResponseEntity.status(HttpStatus.CREATED).body(authService.register(credentials));
  }
}
