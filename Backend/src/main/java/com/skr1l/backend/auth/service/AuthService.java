package com.skr1l.backend.auth.service;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;
import com.skr1l.backend.auth.dto.LoginRequestDto;
import com.skr1l.backend.config.keycloak.KeycloakProperties;
import com.skr1l.backend.exception.userExceptions.UserAlreadyExistsException;
import com.skr1l.backend.user.dto.UserRequestDTO;
import com.skr1l.backend.user.enums.UserStatus;
import com.skr1l.backend.user.repository.UserRepository;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Service;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.server.ResponseStatusException;

import java.net.URI;
import java.util.List;
import java.util.Map;

@Service
public class AuthService {

  private final RestClient restClient;
  private final KeycloakProperties properties;
  private final UserRepository userRepository;

  public AuthService(RestClient keycloakRestClient, KeycloakProperties properties, UserRepository userRepository) {
    this.restClient = keycloakRestClient;
    this.properties = properties;
    this.userRepository = userRepository;
  }

  public String login(LoginRequestDto credentials) {
    boolean blocked = userRepository.findByUsername(credentials.username())
      .map(user -> user.getStatus() == UserStatus.BLOCKED)
      .orElse(false);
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

  public String register(UserRequestDTO request) {
    String token = serviceToken();

    Map<String, Object> body = Map.of(
      "username", request.username(),
      "email", request.email(),
      "firstName", request.username(),
      "lastName", "User",
      "enabled", true,
      "emailVerified", true,
      "credentials", List.of(Map.of("type", "password", "value", request.password(), "temporary", false)));

    try {
      URI location = restClient.post()
        .uri(properties.usersUri())
        .header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
        .contentType(MediaType.APPLICATION_JSON)
        .body(body)
        .retrieve()
        .toBodilessEntity()
        .getHeaders()
        .getLocation();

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
      throw new ResponseStatusException(HttpStatus.BAD_GATEWAY, "Identity provider rejected the request");
    } catch (RestClientException exception) {
      throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Identity provider is unavailable");
    }
  }

  private String serviceToken() {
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
    return response.accessToken();
  }

  @JsonIgnoreProperties(ignoreUnknown = true)
  record TokenResponse(@JsonProperty("access_token") String accessToken) {
  }
}
