package com.skr1l.backend.auth.keycloak;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.skr1l.backend.config.keycloak.KeycloakProperties;
import com.skr1l.backend.exception.userExceptions.UserAlreadyExistsException;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.Collectors;

@Component
public class KeycloakAdminClient {

  private static final Duration EXPIRY_MARGIN = Duration.ofSeconds(30);
  private static final Duration DEFAULT_TOKEN_LIFETIME = Duration.ofMinutes(1);
  private static final int PAGE_SIZE = 1000;

  private final RestClient restClient;
  private final KeycloakProperties properties;
  private final Clock clock;

  private String token;
  private Instant tokenExpiresAt = Instant.MIN;

  public KeycloakAdminClient(RestClient keycloakRestClient, KeycloakProperties properties, Clock clock) {
    this.restClient = keycloakRestClient;
    this.properties = properties;
    this.clock = clock;
  }

  public String createUser(String username, String email, String password) {
    Map<String, Object> body = Map.of(
      "username", username,
      "email", email,
      "firstName", username,
      "lastName", "User",
      "enabled", true,
      "emailVerified", true,
      "credentials", List.of(Map.of("type", "password", "value", password, "temporary", false)));

    try {
      URI location = call(() -> restClient.post()
        .uri(properties.usersUri())
        .header(HttpHeaders.AUTHORIZATION, bearer())
        .contentType(MediaType.APPLICATION_JSON)
        .body(body)
        .retrieve()
        .toBodilessEntity()
        .getHeaders()
        .getLocation());

      if (location == null) {
        throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identity provider returned no user id");
      }
      String path = location.getPath();
      return path.substring(path.lastIndexOf('/') + 1);
    } catch (HttpClientErrorException exception) {
      if (exception.getStatusCode().value() == 409) {
        throw new UserAlreadyExistsException("User with that username or email already exists");
      }
      if (exception.getStatusCode().value() == 400) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Invalid user data");
      }
      throw rejected(exception);
    }
  }

  public void deleteUser(String userId) {
    run(() -> restClient.delete()
      .uri(properties.usersUri() + "/{id}", userId)
      .header(HttpHeaders.AUTHORIZATION, bearer())
      .retrieve()
      .toBodilessEntity());
  }

  public Optional<String> findOrganizationId(String alias) {
    List<Organization> organizations = run(() -> restClient.get()
      .uri(properties.organizationsUri() + "?briefRepresentation=true&first=0&max=" + PAGE_SIZE)
      .header(HttpHeaders.AUTHORIZATION, bearer())
      .retrieve()
      .body(new ParameterizedTypeReference<List<Organization>>() {
      }));

    if (organizations == null) {
      return Optional.empty();
    }
    return organizations.stream()
      .filter(organization -> alias.equals(organization.alias()) && organization.enabled())
      .map(Organization::id)
      .findFirst();
  }

  public void addMember(String organizationId, String userId) {
    run(() -> restClient.post()
      .uri(properties.organizationsUri() + "/{orgId}/members", organizationId)
      .header(HttpHeaders.AUTHORIZATION, bearer())
      .contentType(MediaType.APPLICATION_JSON)
      .body("\"" + userId + "\"")
      .retrieve()
      .toBodilessEntity());
  }

  public List<KeycloakUser> members(String organizationId) {
    List<KeycloakUser> members = run(() -> restClient.get()
      .uri(properties.organizationsUri() + "/{orgId}/members?first=0&max=" + PAGE_SIZE, organizationId)
      .header(HttpHeaders.AUTHORIZATION, bearer())
      .retrieve()
      .body(new ParameterizedTypeReference<List<KeycloakUser>>() {
      }));
    return members == null ? List.of() : members;
  }

  public Optional<KeycloakUser> member(String organizationId, String userId) {
    try {
      return Optional.ofNullable(call(() -> restClient.get()
        .uri(properties.organizationsUri() + "/{orgId}/members/{userId}", organizationId, userId)
        .header(HttpHeaders.AUTHORIZATION, bearer())
        .retrieve()
        .body(KeycloakUser.class)));
    } catch (HttpClientErrorException exception) {
      if (exception.getStatusCode().value() == 404) {
        return Optional.empty();
      }
      throw rejected(exception);
    }
  }

  public Set<String> realmRoles(String userId) {
    List<Role> roles = run(() -> restClient.get()
      .uri(properties.usersUri() + "/{id}/role-mappings/realm", userId)
      .header(HttpHeaders.AUTHORIZATION, bearer())
      .retrieve()
      .body(new ParameterizedTypeReference<List<Role>>() {
      }));
    if (roles == null) {
      return Set.of();
    }
    return roles.stream().map(Role::name).collect(Collectors.toUnmodifiableSet());
  }

  public void assignRealmRoles(String userId, Collection<String> roleNames) {
    if (roleNames.isEmpty()) {
      return;
    }
    List<Role> roles = roleNames.stream().map(this::role).toList();
    run(() -> restClient.post()
      .uri(properties.usersUri() + "/{id}/role-mappings/realm", userId)
      .header(HttpHeaders.AUTHORIZATION, bearer())
      .contentType(MediaType.APPLICATION_JSON)
      .body(roles)
      .retrieve()
      .toBodilessEntity());
  }

  public void removeRealmRoles(String userId, Collection<String> roleNames) {
    if (roleNames.isEmpty()) {
      return;
    }
    List<Role> roles = roleNames.stream().map(this::role).toList();
    run(() -> restClient.method(HttpMethod.DELETE)
      .uri(properties.usersUri() + "/{id}/role-mappings/realm", userId)
      .header(HttpHeaders.AUTHORIZATION, bearer())
      .contentType(MediaType.APPLICATION_JSON)
      .body(roles)
      .retrieve()
      .toBodilessEntity());
  }

  private Role role(String name) {
    Role role = run(() -> restClient.get()
      .uri(properties.rolesUri() + "/{name}", name)
      .header(HttpHeaders.AUTHORIZATION, bearer())
      .retrieve()
      .body(Role.class));
    if (role == null) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identity provider returned no role " + name);
    }
    return role;
  }

  private <T> T run(Supplier<T> request) {
    try {
      return call(request);
    } catch (HttpClientErrorException exception) {
      throw rejected(exception);
    }
  }

  private <T> T call(Supplier<T> request) {
    try {
      return request.get();
    } catch (HttpClientErrorException.Unauthorized expired) {
      invalidateToken();
      return request.get();
    } catch (HttpClientErrorException exception) {
      throw exception;
    } catch (RestClientException exception) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Identity provider is unavailable");
    }
  }

  private ResponseStatusException rejected(HttpClientErrorException exception) {
    return new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identity provider rejected the request");
  }

  private String bearer() {
    return "Bearer " + serviceToken();
  }

  private synchronized void invalidateToken() {
    token = null;
    tokenExpiresAt = Instant.MIN;
  }

  private synchronized String serviceToken() {
    Instant now = clock.instant();
    if (token != null && tokenExpiresAt.minus(EXPIRY_MARGIN).isAfter(now)) {
      return token;
    }

    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "client_credentials");
    form.add("client_id", properties.clientId());
    form.add("client_secret", properties.clientSecret());

    TokenResponse response;
    try {
      response = restClient.post()
        .uri(properties.tokenUri())
        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
        .body(form)
        .retrieve()
        .body(TokenResponse.class);
    } catch (HttpClientErrorException exception) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identity provider rejected the service client");
    } catch (RestClientException exception) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Identity provider is unavailable");
    }

    if (response == null || response.accessToken() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identity provider returned no access token");
    }

    Duration lifetime = response.expiresIn() == null
      ? DEFAULT_TOKEN_LIFETIME
      : Duration.ofSeconds(response.expiresIn());
    token = response.accessToken();
    tokenExpiresAt = now.plus(lifetime);
    return token;
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record TokenResponse(@JsonProperty("access_token") String accessToken,
                       @JsonProperty("expires_in") Long expiresIn) {
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record Organization(String id, String alias, boolean enabled) {
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record Role(String id, String name) {
  }
}
