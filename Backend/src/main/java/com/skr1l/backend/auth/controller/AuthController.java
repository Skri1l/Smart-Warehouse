package com.skr1l.backend.auth.controller;

import com.skr1l.backend.auth.dto.LoginRequestDto;
import com.skr1l.backend.auth.dto.LoginResponseDto;
import com.skr1l.backend.auth.dto.RegisterRequestDto;
import com.skr1l.backend.auth.service.AuthService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.security.SecurityRequirements;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@Tag(name = "Authentication", description = "Sign-in and self-registration through the identity provider")
@RestController
@RequiredArgsConstructor
@RequestMapping("/auth")
@SecurityRequirements
public class AuthController {

  private final AuthService authService;

  @Operation(summary = "Sign in and get an access token")
  @ApiResponse(responseCode = "200", description = "Signed in")
  @ApiResponse(responseCode = "400", description = "Username or password is blank")
  @ApiResponse(responseCode = "401", description = "Wrong username or password, or the user is blocked")
  @ApiResponse(responseCode = "503", description = "Identity provider is unavailable")
  @PostMapping("/login")
  public ResponseEntity<LoginResponseDto> login(
    @Valid @RequestBody LoginRequestDto credentials) {

    return ResponseEntity.ok(new LoginResponseDto(authService.login(credentials)));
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
