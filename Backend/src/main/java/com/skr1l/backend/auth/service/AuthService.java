package com.skr1l.backend.auth.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.skr1l.backend.auth.dto.LoginRequestDto;
import com.skr1l.backend.auth.dto.RegisterRequestDto;
import com.skr1l.backend.auth.keycloak.KeycloakAdminClient;
import com.skr1l.backend.company.CompanyTenantResolver;
import com.skr1l.backend.config.keycloak.KeycloakProperties;
import com.skr1l.backend.user.enums.UserStatus;
import com.skr1l.backend.user.repository.UserRepository;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AuthService {

  private final RestClient restClient;
  private final KeycloakProperties properties;
  private final UserRepository userRepository;
  private final KeycloakAdminClient keycloakAdminClient;

  public AuthService(RestClient keycloakRestClient, KeycloakProperties properties, UserRepository userRepository,
                     KeycloakAdminClient keycloakAdminClient) {
    this.restClient = keycloakRestClient;
    this.properties = properties;
    this.userRepository = userRepository;
    this.keycloakAdminClient = keycloakAdminClient;
  }

  public String login(LoginRequestDto credentials) {
    boolean blocked = CompanyTenantResolver.asSystem(() -> userRepository.findByUsername(credentials.username())
      .map(user -> user.getStatus() == UserStatus.BLOCKED)
      .orElse(false));
    if (blocked) {
      throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "User is blocked");
    }

    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "password");
    form.add("client_id", properties.clientId());
    form.add("client_secret", properties.clientSecret());
    form.add("username", credentials.username());
    form.add("password", credentials.password());

    TokenResponse response;
    try {
      response = restClient.post()
        .uri(properties.tokenUri())
        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
        .body(form)
        .retrieve()
        .body(TokenResponse.class);
    } catch (HttpClientErrorException exception) {
      if (exception.getStatusCode().value() == 400 || exception.getStatusCode().value() == 401) {
        throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Wrong username or password");
      }
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identity provider rejected the request");
    } catch (RestClientException exception) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Identity provider is unavailable");
    }

    if (response == null || response.accessToken() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identity provider returned no access token");
    }
    return response.accessToken();
  }

  /**
   * Creates the user in Keycloak and adds it to the company's organization. The user gets no
   * role: the company admin assigns one (CompanyMemberController) before it sees any data.
   */
  public String register(RegisterRequestDto request) {
    String organizationId = keycloakAdminClient.findOrganizationId(request.companyAlias())
      .orElseThrow(() -> new ResponseStatusException(HttpStatus.BAD_REQUEST, "Unknown company"));

    String userId = keycloakAdminClient.createUser(request.username(), request.email(), request.password());
    try {
      keycloakAdminClient.addMember(organizationId, userId);
    } catch (RuntimeException exception) {
      keycloakAdminClient.deleteUser(userId);
      throw exception;
    }
    return userId;
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record TokenResponse(@JsonProperty("access_token") String accessToken) {
  }
}
