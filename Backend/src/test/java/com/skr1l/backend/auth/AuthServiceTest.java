package com.skr1l.backend.auth;

import com.skr1l.backend.auth.dto.LoginRequestDto;
import com.skr1l.backend.auth.service.AuthService;
import com.skr1l.backend.config.KeycloakProperties;
import com.skr1l.backend.exception.userExceptions.UserAlreadyExistsException;
import com.skr1l.backend.user.dto.UserRequestDTO;
import com.skr1l.backend.user.User;
import com.skr1l.backend.user.enums.UserStatus;
import com.skr1l.backend.user.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.content;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withCreatedEntity;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class AuthServiceTest {

  private static final String USERS_URI = "http://keycloak/admin/realms/smart-warehouse/users";
  private static final String TOKEN_URI = "http://keycloak/realms/smart-warehouse/protocol/openid-connect/token";

  private MockRestServiceServer server;
  private UserRepository userRepository;
  private AuthService authService;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder();
    server = MockRestServiceServer.bindTo(builder).build();
    userRepository = mock(UserRepository.class);
    var properties = new KeycloakProperties(
      "http://keycloak", "http://keycloak/realms/smart-warehouse", "smart-warehouse", "backend", "secret");
    authService = new AuthService(builder.build(), properties, userRepository);
  }

  @Test
  void loginShouldReturnAccessTokenWhenCredentialsAreValid() {
    server.expect(requestTo(TOKEN_URI))
      .andExpect(method(HttpMethod.POST))
      .andExpect(content().contentTypeCompatibleWith(MediaType.APPLICATION_FORM_URLENCODED))
      .andExpect(content().string(org.hamcrest.Matchers.containsString("grant_type=password")))
      .andRespond(withSuccess("{\"access_token\":\"kc-token\",\"expires_in\":300}", MediaType.APPLICATION_JSON));

    assertEquals("kc-token", authService.login(new LoginRequestDto("worker", "password")));
    server.verify();
  }

  @Test
  void loginShouldRejectWrongCredentials() {
    server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

    var exception = assertThrows(ResponseStatusException.class,
      () -> authService.login(new LoginRequestDto("worker", "wrong")));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
  }

  @Test
  void loginShouldTreatInvalidGrantAsWrongCredentials() {
    server.expect(requestTo(TOKEN_URI)).andRespond(withStatus(HttpStatus.BAD_REQUEST));

    var exception = assertThrows(ResponseStatusException.class,
      () -> authService.login(new LoginRequestDto("worker", "wrong")));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
  }

  @Test
  void loginShouldRejectBlockedUserWithoutCallingKeycloak() {
    var user = new User();
    user.setStatus(UserStatus.BLOCKED);
    when(userRepository.findByUsername("worker")).thenReturn(Optional.of(user));

    var exception = assertThrows(ResponseStatusException.class,
      () -> authService.login(new LoginRequestDto("worker", "password")));

    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatusCode());
    server.verify();
  }

  @Test
  void loginShouldReportUnavailableIdentityProvider() {
    server.expect(requestTo(TOKEN_URI)).andRespond(withServerError());

    var exception = assertThrows(ResponseStatusException.class,
      () -> authService.login(new LoginRequestDto("worker", "password")));

    assertEquals(HttpStatus.SERVICE_UNAVAILABLE, exception.getStatusCode());
  }

  @Test
  void registerShouldCreateKeycloakUserAndReturnItsId() {
    server.expect(requestTo(TOKEN_URI))
      .andRespond(withSuccess("{\"access_token\":\"svc-token\"}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(USERS_URI))
      .andExpect(method(HttpMethod.POST))
      .andExpect(org.springframework.test.web.client.match.MockRestRequestMatchers.header("Authorization", "Bearer svc-token"))
      .andRespond(withCreatedEntity(URI.create(USERS_URI + "/abc-123")));
    server.expect(requestTo(USERS_URI + "/abc-123/role-mappings/realm/available"))
      .andExpect(method(HttpMethod.GET))
      .andRespond(withSuccess(
        "[{\"id\":\"r-1\",\"name\":\"MANAGER\"},{\"id\":\"r-2\",\"name\":\"WORKER\"}]", MediaType.APPLICATION_JSON));
    server.expect(requestTo(USERS_URI + "/abc-123/role-mappings/realm"))
      .andExpect(method(HttpMethod.POST))
      .andExpect(content().json("[{\"id\":\"r-2\",\"name\":\"WORKER\"}]"))
      .andRespond(withStatus(HttpStatus.NO_CONTENT));

    assertEquals("abc-123", authService.register(new UserRequestDTO("w@example.com", "worker", "password")));
    server.verify();
  }

  @Test
  void registerShouldSucceedWhenTheRoleCannotBeAssigned() {
    server.expect(requestTo(TOKEN_URI))
      .andRespond(withSuccess("{\"access_token\":\"svc-token\"}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(USERS_URI)).andRespond(withCreatedEntity(URI.create(USERS_URI + "/abc-123")));
    server.expect(requestTo(USERS_URI + "/abc-123/role-mappings/realm/available"))
      .andRespond(withStatus(HttpStatus.FORBIDDEN));

    assertEquals("abc-123", authService.register(new UserRequestDTO("w@example.com", "worker", "password")));
    server.verify();
  }

  @Test
  void registerShouldSkipTheRoleWhenTheRealmHasNone() {
    server.expect(requestTo(TOKEN_URI))
      .andRespond(withSuccess("{\"access_token\":\"svc-token\"}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(USERS_URI)).andRespond(withCreatedEntity(URI.create(USERS_URI + "/abc-123")));
    server.expect(requestTo(USERS_URI + "/abc-123/role-mappings/realm/available"))
      .andRespond(withSuccess("[]", MediaType.APPLICATION_JSON));

    assertEquals("abc-123", authService.register(new UserRequestDTO("w@example.com", "worker", "password")));
    server.verify();
  }

  @Test
  void registerShouldRejectDuplicateUser() {
    server.expect(requestTo(TOKEN_URI))
      .andRespond(withSuccess("{\"access_token\":\"svc-token\"}", MediaType.APPLICATION_JSON));
    server.expect(requestTo(USERS_URI)).andRespond(withStatus(HttpStatus.CONFLICT));

    assertThrows(UserAlreadyExistsException.class,
      () -> authService.register(new UserRequestDTO("w@example.com", "worker", "password")));
  }
}
