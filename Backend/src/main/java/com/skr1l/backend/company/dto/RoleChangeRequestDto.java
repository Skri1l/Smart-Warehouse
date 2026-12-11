package com.skr1l.backend.company.dto;

import com.skr1l.backend.user.enums.UserRole;
import jakarta.validation.constraints.NotNull;

public record RoleChangeRequestDto(
  @NotNull UserRole role
) {
}
