package com.skr1l.backend.company.dto;

import com.skr1l.backend.user.enums.UserRole;

public record CompanyMemberDto(
  String id,
  String username,
  String email,
  UserRole role
) {
}
