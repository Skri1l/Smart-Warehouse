package com.skr1l.backend.auth.dto;

import jakarta.validation.constraints.NotBlank;

public record RegisterRequestDto(
  @NotBlank String email,
  @NotBlank String username,
  @NotBlank String password,
  @NotBlank String companyAlias
) {
}
