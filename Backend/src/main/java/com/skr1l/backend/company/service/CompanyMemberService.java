package com.skr1l.backend.company.service;

import com.skr1l.backend.auth.keycloak.KeycloakAdminClient;
import com.skr1l.backend.auth.keycloak.KeycloakUser;
import com.skr1l.backend.company.CompanyContext;
import com.skr1l.backend.company.dto.CompanyMemberDto;
import com.skr1l.backend.user.enums.UserRole;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class CompanyMemberService {

  private static final Set<String> APP_ROLES = Arrays.stream(UserRole.values())
    .map(Enum::name)
    .collect(Collectors.toUnmodifiableSet());

  private final KeycloakAdminClient keycloakAdminClient;
  private final CompanyContext companyContext;

  public List<CompanyMemberDto> getMembers() {
    String organizationId = currentOrganizationId();
    return keycloakAdminClient.members(organizationId).stream()
      .map(this::toDto)
      .sorted(Comparator.comparing(CompanyMemberDto::username, Comparator.nullsLast(Comparator.naturalOrder())))
      .toList();
  }

  public CompanyMemberDto changeRole(String userId, UserRole role) {
    KeycloakUser member = requireOtherMember(userId);

    Set<String> current = appRoles(userId);
    keycloakAdminClient.removeRealmRoles(userId, current.stream().filter(name -> !name.equals(role.name())).toList());
    if (!current.contains(role.name())) {
      keycloakAdminClient.assignRealmRoles(userId, List.of(role.name()));
    }
    return new CompanyMemberDto(member.id(), member.username(), member.email(), role);
  }

  public void revokeRoles(String userId) {
    requireOtherMember(userId);
    keycloakAdminClient.removeRealmRoles(userId, List.copyOf(appRoles(userId)));
  }

  private KeycloakUser requireOtherMember(String userId) {
    if (userId.equals(companyContext.currentUserId())) {
      throw new ResponseStatusException(HttpStatus.CONFLICT, "You cannot change your own role");
    }
    return keycloakAdminClient.member(currentOrganizationId(), userId)
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Company member is not found"));
  }

  private String currentOrganizationId() {
    String company = companyContext.currentCompany();
    return keycloakAdminClient.findOrganizationId(company)
      .orElseThrow(() -> new AccessDeniedException("Company " + company + " is not available"));
  }

  private Set<String> appRoles(String userId) {
    return keycloakAdminClient.realmRoles(userId).stream()
      .filter(APP_ROLES::contains)
      .collect(Collectors.toUnmodifiableSet());
  }

  private CompanyMemberDto toDto(KeycloakUser user) {
    Set<String> roles = appRoles(user.id());
    UserRole role = Arrays.stream(UserRole.values())
      .sorted(Comparator.comparingInt(CompanyMemberService::rank))
      .filter(candidate -> roles.contains(candidate.name()))
      .findFirst()
      .orElse(null);
    return new CompanyMemberDto(user.id(), user.username(), user.email(), role);
  }

  private static int rank(UserRole role) {
    return switch (role) {
      case ADMIN -> 0;
      case MANAGER -> 1;
      case WORKER -> 2;
    };
  }
}
