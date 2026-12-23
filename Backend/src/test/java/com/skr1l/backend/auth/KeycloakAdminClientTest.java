package com.skr1l.backend.auth;

import com.skr1l.backend.auth.keycloak.KeycloakAdminClient;
import com.skr1l.backend.auth.keycloak.KeycloakUser;
import com.skr1l.backend.config.keycloak.KeycloakProperties;
import com.skr1l.backend.exception.userExceptions.UserAlreadyExistsException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.function.Executable;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.springframework.test.web.client.ExpectedCount.once;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withCreatedEntity;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withNoContent;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withResourceNotFound;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class KeycloakAdminClientTest {

  private static final String ADMIN = "http://keycloak/admin/realms/smart-warehouse";
  private static final String ORGANIZATIONS = ADMIN + "/organizations?briefRepresentation=true&first=0&max=1000";
  private static final String TOKEN_URI = "http://keycloak/realms/smart-warehouse/protocol/openid-connect/token";

  private MockRestServiceServer server;
  private KeycloakAdminClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    var properties = new KeycloakProperties(
      "http://keycloak", "http://keycloak/realms/smart-warehouse", "smart-warehouse", "backend", "secret");
    client = new KeycloakAdminClient(builder.build(), properties,
      Clock.fixed(Instant.parse("2026-12-11T10:00:00Z"), ZoneOffset.UTC));
  }

  @Test
  void findOrganizationIdShouldMatchEnabledOrganizationByAlias() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/organizations?briefRepresentation=true&first=0&max=1000"))
      .andExpect(header("Authorization", "Bearer svc-token"))
      .andRespond(withSuccess("""
        [{"id":"org-1","alias":"mcdonalds","enabled":true},
         {"id":"org-2","alias":"kfc","enabled":false},
         {"id":"org-3","alias":"kfc-old","enabled":true}]
        """, MediaType.APPLICATION_JSON));

    assertEquals(Optional.of("org-1"), client.findOrganizationId("mcdonalds"));
    server.verify();
  }

  @Test
  void findOrganizationIdShouldIgnoreDisabledOrganization() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/organizations?briefRepresentation=true&first=0&max=1000"))
      .andRespond(withSuccess("[{\"id\":\"org-2\",\"alias\":\"kfc\",\"enabled\":false}]", MediaType.APPLICATION_JSON));

    assertEquals(Optional.empty(), client.findOrganizationId("kfc"));
  }

  @Test
  void createUserShouldReturnIdFromLocation() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/users"))
      .andExpect(method(HttpMethod.POST))
      .andRespond(withCreatedEntity(URI.create(ADMIN + "/users/abc-123")));

    assertEquals("abc-123", client.createUser("worker", "w@example.com", "password"));
  }

  @Test
  void createUserShouldRejectDuplicate() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/users")).andRespond(withStatus(HttpStatus.CONFLICT));

    assertThrows(UserAlreadyExistsException.class, () -> client.createUser("worker", "w@example.com", "password"));
  }

  @Test
  void serviceTokenShouldBeReusedUntilItExpires() {
    expectToken("svc-token");
    server.expect(once(), requestTo(ADMIN + "/organizations/org-1/members"))
      .andExpect(method(HttpMethod.POST))
      .andExpect(header("Authorization", "Bearer svc-token"))
      .andExpect(content().string("\"user-1\""))
      .andRespond(withStatus(HttpStatus.CREATED));
    server.expect(once(), requestTo(ADMIN + "/organizations/org-1/members"))
      .andExpect(header("Authorization", "Bearer svc-token"))
      .andRespond(withStatus(HttpStatus.CREATED));

    client.addMember("org-1", "user-1");
    client.addMember("org-1", "user-2");
    server.verify();
  }

  @Test
  void rejectedTokenShouldBeRenewedOnce() {
    expectToken("old-token");
    server.expect(requestTo(ADMIN + "/users/user-1/role-mappings/realm"))
      .andExpect(header("Authorization", "Bearer old-token"))
      .andRespond(withStatus(HttpStatus.UNAUTHORIZED));
    expectToken("new-token");
    server.expect(requestTo(ADMIN + "/users/user-1/role-mappings/realm"))
      .andExpect(header("Authorization", "Bearer new-token"))
      .andRespond(withSuccess("[{\"id\":\"r1\",\"name\":\"WORKER\"}]", MediaType.APPLICATION_JSON));

    assertEquals(Set.of("WORKER"), client.realmRoles("user-1"));
    server.verify();
  }

  @Test
  void memberShouldBeEmptyWhenUserIsNotInOrganization() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/organizations/org-1/members/user-9")).andRespond(withResourceNotFound());

    assertEquals(Optional.empty(), client.member("org-1", "user-9"));
  }

  @Test
  void membersShouldReturnUsersOfOrganization() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/organizations/org-1/members?first=0&max=1000"))
      .andRespond(withSuccess("[{\"id\":\"u1\",\"username\":\"anna\",\"email\":\"a@x\",\"enabled\":true}]",
        MediaType.APPLICATION_JSON));

    assertEquals(List.of(new KeycloakUser("u1", "anna", "a@x")), client.members("org-1"));
  }

  @Test
  void assignRealmRolesShouldPostRoleRepresentations() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/roles/MANAGER"))
      .andRespond(withSuccess("{\"id\":\"role-m\",\"name\":\"MANAGER\",\"composite\":false}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(ADMIN + "/users/user-1/role-mappings/realm"))
      .andExpect(method(HttpMethod.POST))
      .andExpect(content().json("[{\"id\":\"role-m\",\"name\":\"MANAGER\"}]"))
      .andRespond(withNoContent());

    client.assignRealmRoles("user-1", List.of("MANAGER"));
    server.verify();
  }

  @Test
  void removeRealmRolesShouldDeleteRoleRepresentations() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/roles/WORKER"))
      .andRespond(withSuccess("{\"id\":\"role-w\",\"name\":\"WORKER\"}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(ADMIN + "/users/user-1/role-mappings/realm"))
      .andExpect(method(HttpMethod.DELETE))
      .andExpect(content().json("[{\"id\":\"role-w\",\"name\":\"WORKER\"}]"))
      .andRespond(withNoContent());

    client.removeRealmRoles("user-1", List.of("WORKER"));
    server.verify();
  }

  @Test
  void forbiddenAdminCallShouldBeReportedAsBadGateway() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/organizations/org-1/members?first=0&max=1000"))
      .andRespond(withStatus(HttpStatus.FORBIDDEN));

    var exception = assertThrows(ResponseStatusException.class, () -> client.members("org-1"));
    assertEquals(HttpStatus.BAD_GATEWAY, exception.getStatusCode());
  }

  private void expectToken(String token) {
    server.expect(requestTo(TOKEN_URI))
      .andExpect(method(HttpMethod.POST))
      .andExpect(content().string(org.hamcrest.Matchers.containsString("grant_type=client_credentials")))
      .andRespond(withSuccess("{\"access_token\":\"" + token + "\",\"expires_in\":300}", MediaType.APPLICATION_JSON));
  }

  @Test
  void findOrganizationIdShouldSkipOrganizationsWithOtherAliases() {
    expectToken("svc-token");
    server.expect(requestTo(ORGANIZATIONS)).andRespond(withSuccess("""
      [{"id":"org-1","alias":"mcdonalds","enabled":true},
       {"id":"org-2","alias":"kfc","enabled":true}]
      """, MediaType.APPLICATION_JSON));

    assertEquals(Optional.of("org-2"), client.findOrganizationId("kfc"));
  }

  @Test
  void findOrganizationIdShouldBeEmptyForEmptyResponse() {
    expectToken("svc-token");
    server.expect(requestTo(ORGANIZATIONS)).andRespond(withSuccess());

    assertEquals(Optional.empty(), client.findOrganizationId("kfc"));
  }

  @Test
  void createUserShouldRejectResponseWithoutLocation() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/users")).andRespond(withStatus(HttpStatus.CREATED));

    assertStatus(HttpStatus.BAD_GATEWAY, () -> client.createUser("worker", "w@example.com", "password"));
  }

  @Test
  void createUserShouldReportInvalidData() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/users")).andRespond(withStatus(HttpStatus.BAD_REQUEST));

    assertStatus(HttpStatus.BAD_REQUEST, () -> client.createUser("worker", "w@example.com", "password"));
  }

  @Test
  void createUserShouldReportOtherRejectionsAsBadGateway() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/users")).andRespond(withStatus(HttpStatus.FORBIDDEN));

    assertStatus(HttpStatus.BAD_GATEWAY, () -> client.createUser("worker", "w@example.com", "password"));
  }

  @Test
  void deleteUserShouldCallAdminApi() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/users/user-1"))
      .andExpect(method(HttpMethod.DELETE))
      .andExpect(header("Authorization", "Bearer svc-token"))
      .andRespond(withNoContent());

    client.deleteUser("user-1");
    server.verify();
  }

  @Test
  void membersShouldBeEmptyForEmptyResponse() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/organizations/org-1/members?first=0&max=1000")).andRespond(withSuccess());

    assertEquals(List.of(), client.members("org-1"));
  }

  @Test
  void memberShouldReturnUserOfOrganization() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/organizations/org-1/members/u1"))
      .andRespond(withSuccess("{\"id\":\"u1\",\"username\":\"anna\",\"email\":\"a@x\"}", MediaType.APPLICATION_JSON));

    assertEquals(Optional.of(new KeycloakUser("u1", "anna", "a@x")), client.member("org-1", "u1"));
  }

  @Test
  void memberShouldReportOtherRejectionsAsBadGateway() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/organizations/org-1/members/u1")).andRespond(withStatus(HttpStatus.FORBIDDEN));

    assertStatus(HttpStatus.BAD_GATEWAY, () -> client.member("org-1", "u1"));
  }

  @Test
  void realmRolesShouldBeEmptyForEmptyResponse() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/users/user-1/role-mappings/realm")).andRespond(withSuccess());

    assertEquals(Set.of(), client.realmRoles("user-1"));
  }

  @Test
  void emptyRoleListShouldNotCallIdentityProvider() {
    client.assignRealmRoles("user-1", List.of());
    client.removeRealmRoles("user-1", List.of());

    server.verify();
  }

  @Test
  void assignRealmRolesShouldRejectUnknownRole() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/roles/MANAGER")).andRespond(withSuccess());

    assertStatus(HttpStatus.BAD_GATEWAY, () -> client.assignRealmRoles("user-1", List.of("MANAGER")));
  }

  @Test
  void failedAdminCallShouldBeReportedAsUnavailable() {
    expectToken("svc-token");
    server.expect(requestTo(ADMIN + "/users/user-1")).andRespond(withServerError());

    assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> client.deleteUser("user-1"));
  }

  @Test
  void rejectedServiceClientShouldBeReportedAsBadGateway() {
    server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

    assertStatus(HttpStatus.BAD_GATEWAY, () -> client.deleteUser("user-1"));
  }

  @Test
  void failedTokenRequestShouldBeReportedAsUnavailable() {
    server.expect(requestTo(TOKEN_URI)).andRespond(withServerError());

    assertStatus(HttpStatus.SERVICE_UNAVAILABLE, () -> client.deleteUser("user-1"));
  }

  @Test
  void emptyTokenResponseShouldBeRejected() {
    server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess());

    assertStatus(HttpStatus.BAD_GATEWAY, () -> client.deleteUser("user-1"));
  }

  @Test
  void tokenResponseWithoutTokenShouldBeRejected() {
    server.expect(requestTo(TOKEN_URI)).andRespond(withSuccess("{}", MediaType.APPLICATION_JSON));

    assertStatus(HttpStatus.BAD_GATEWAY, () -> client.deleteUser("user-1"));
  }

  @Test
  void tokenWithoutLifetimeShouldBeReused() {
    server.expect(once(), requestTo(TOKEN_URI))
      .andRespond(withSuccess("{\"access_token\":\"svc-token\"}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(ADMIN + "/users/user-1")).andRespond(withNoContent());
    server.expect(requestTo(ADMIN + "/users/user-2")).andRespond(withNoContent());

    client.deleteUser("user-1");
    client.deleteUser("user-2");
    server.verify();
  }

  @Test
  void tokenCloseToExpirationShouldBeRequestedAgain() {
    server.expect(requestTo(TOKEN_URI))
      .andRespond(withSuccess("{\"access_token\":\"short\",\"expires_in\":20}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(ADMIN + "/users/user-1"))
      .andExpect(header("Authorization", "Bearer short"))
      .andRespond(withNoContent());
    expectToken("fresh");
    server.expect(requestTo(ADMIN + "/users/user-2"))
      .andExpect(header("Authorization", "Bearer fresh"))
      .andRespond(withNoContent());

    client.deleteUser("user-1");
    client.deleteUser("user-2");
    server.verify();
  }

  private void assertStatus(HttpStatus expected, Executable action) {
    assertEquals(expected, assertThrows(ResponseStatusException.class, action).getStatusCode());
  }
}
