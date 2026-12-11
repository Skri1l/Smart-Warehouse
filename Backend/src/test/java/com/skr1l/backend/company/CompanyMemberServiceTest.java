package com.skr1l.backend.company;

import com.skr1l.backend.auth.keycloak.KeycloakAdminClient;
import com.skr1l.backend.auth.keycloak.KeycloakUser;
import com.skr1l.backend.company.dto.CompanyMemberDto;
import com.skr1l.backend.company.service.CompanyMemberService;
import com.skr1l.backend.user.enums.UserRole;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.Mockito.lenient;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class CompanyMemberServiceTest {

  @Mock
  private KeycloakAdminClient keycloakAdminClient;

  @Mock
  private CompanyContext companyContext;

  private CompanyMemberService service;

  @BeforeEach
  void setUp() {
    service = new CompanyMemberService(keycloakAdminClient, companyContext);
    lenient().when(companyContext.currentCompany()).thenReturn("kfc");
    lenient().when(companyContext.currentUserId()).thenReturn("admin-id");
    lenient().when(keycloakAdminClient.findOrganizationId("kfc")).thenReturn(Optional.of("org-kfc"));
  }

  @Test
  void getMembersShouldReturnHighestAppRoleAndNullForUsersWaitingForApproval() {
    when(keycloakAdminClient.members("org-kfc")).thenReturn(List.of(
      new KeycloakUser("u2", "zoe", "z@kfc"),
      new KeycloakUser("u1", "anna", "a@kfc")));
    when(keycloakAdminClient.realmRoles("u1")).thenReturn(Set.of("WORKER", "MANAGER", "offline_access"));
    when(keycloakAdminClient.realmRoles("u2")).thenReturn(Set.of("default-roles-smart-warehouse"));

    List<CompanyMemberDto> members = service.getMembers();

    assertEquals(List.of(
      new CompanyMemberDto("u1", "anna", "a@kfc", UserRole.MANAGER),
      new CompanyMemberDto("u2", "zoe", "z@kfc", null)), members);
  }

  @Test
  void changeRoleShouldLeaveExactlyTheRequestedRole() {
    when(keycloakAdminClient.member("org-kfc", "u1")).thenReturn(Optional.of(new KeycloakUser("u1", "anna", "a@kfc")));
    when(keycloakAdminClient.realmRoles("u1")).thenReturn(Set.of("WORKER", "offline_access"));

    CompanyMemberDto result = service.changeRole("u1", UserRole.MANAGER);

    assertEquals(new CompanyMemberDto("u1", "anna", "a@kfc", UserRole.MANAGER), result);
    verify(keycloakAdminClient).removeRealmRoles("u1", List.of("WORKER"));
    verify(keycloakAdminClient).assignRealmRoles("u1", List.of("MANAGER"));
  }

  @Test
  void changeRoleShouldNotAssignRoleTheMemberAlreadyHas() {
    when(keycloakAdminClient.member("org-kfc", "u1")).thenReturn(Optional.of(new KeycloakUser("u1", "anna", "a@kfc")));
    when(keycloakAdminClient.realmRoles("u1")).thenReturn(Set.of("WORKER"));

    service.changeRole("u1", UserRole.WORKER);

    verify(keycloakAdminClient).removeRealmRoles("u1", List.of());
    verify(keycloakAdminClient, never()).assignRealmRoles(any(), anyCollection());
  }

  @Test
  void changeRoleShouldRejectUserFromAnotherCompany() {
    when(keycloakAdminClient.member("org-kfc", "mcd-user")).thenReturn(Optional.empty());

    var exception = assertThrows(ResponseStatusException.class, () -> service.changeRole("mcd-user", UserRole.ADMIN));

    assertEquals(HttpStatus.NOT_FOUND, exception.getStatusCode());
    verify(keycloakAdminClient, never()).assignRealmRoles(any(), anyCollection());
  }

  @Test
  void adminShouldNotChangeOwnRole() {
    var exception = assertThrows(ResponseStatusException.class, () -> service.revokeRoles("admin-id"));

    assertEquals(HttpStatus.CONFLICT, exception.getStatusCode());
    verify(keycloakAdminClient, never()).removeRealmRoles(any(), anyCollection());
  }

  @Test
  void revokeRolesShouldRemoveAllAppRoles() {
    when(keycloakAdminClient.member("org-kfc", "u1")).thenReturn(Optional.of(new KeycloakUser("u1", "anna", "a@kfc")));
    when(keycloakAdminClient.realmRoles("u1")).thenReturn(Set.of("MANAGER", "offline_access"));

    service.revokeRoles("u1");

    verify(keycloakAdminClient).removeRealmRoles("u1", List.of("MANAGER"));
  }

  @Test
  void unknownCompanyShouldBeDenied() {
    when(keycloakAdminClient.findOrganizationId("kfc")).thenReturn(Optional.empty());

    assertThrows(AccessDeniedException.class, () -> service.getMembers());
  }
}
