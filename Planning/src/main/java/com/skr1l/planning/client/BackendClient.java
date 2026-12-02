package com.skr1l.planning.client;

import com.skr1l.planning.client.dto.ImportResultDto;
import com.skr1l.planning.client.dto.LoginRequestDto;
import com.skr1l.planning.client.dto.LoginResponseDto;
import com.skr1l.planning.client.dto.PlanningSnapshotDto;
import com.skr1l.planning.client.dto.RecommendationBatchDto;
import com.skr1l.planning.config.BackendProperties;
import com.skr1l.planning.exception.BackendUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.function.Function;

/**
 * Talks to the Backend. Signs in with the configured user, keeps the token for a while
 * (Backend tokens live 15 minutes) and signs in again once on 401.
 */
@Component
public class BackendClient {

  private static final Logger log = LoggerFactory.getLogger(BackendClient.class);

  /** Shorter than the Backend token lifetime so a token never expires in the middle of a run. */
  static final Duration TOKEN_REUSE = Duration.ofMinutes(10);

  private final RestClient restClient;
  private final BackendProperties properties;
  private final Clock clock;

  private String token;
  private Instant tokenIssuedAt;

  public BackendClient(RestClient backendRestClient, BackendProperties properties, Clock clock) {
    this.restClient = backendRestClient;
    this.properties = properties;
    this.clock = clock;
  }

  public PlanningSnapshotDto getSnapshot(Collection<String> skus, LocalDate historyFrom, LocalDate historyTo) {
    return call("load planning data", bearer -> restClient.get()
      .uri(builder -> builder.path("/planning/snapshot")
        .queryParam("sku", skus.toArray())
        .queryParam("historyFrom", historyFrom)
        .queryParam("historyTo", historyTo)
        .build())
      .header(HttpHeaders.AUTHORIZATION, bearer)
      .retrieve()
      .body(PlanningSnapshotDto.class));
  }

  public ImportResultDto saveRecommendations(RecommendationBatchDto batch) {
    return call("save recommendations", bearer -> restClient.post()
      .uri("/planning/recommendations")
      .header(HttpHeaders.AUTHORIZATION, bearer)
      .contentType(MediaType.APPLICATION_JSON)
      .body(batch)
      .retrieve()
      .body(ImportResultDto.class));
  }

  private <T> T call(String action, Function<String, T> request) {
    try {
      try {
        return request.apply("Bearer " + token(false));
      } catch (HttpClientErrorException.Unauthorized expired) {
        log.info("Backend rejected the token, signing in again");
        return request.apply("Bearer " + token(true));
      }
    } catch (HttpClientErrorException exception) {
      if (exception.getStatusCode() == HttpStatus.FORBIDDEN) {
        throw new BackendUnavailableException("Cannot " + action
          + ": the planning user needs the MANAGER or ADMIN role", exception);
      }
      throw new BackendUnavailableException("Cannot " + action + ": backend answered "
        + exception.getStatusCode().value() + " " + exception.getResponseBodyAsString(), exception);
    } catch (RestClientException exception) {
      throw new BackendUnavailableException("Cannot " + action + ": backend is unavailable", exception);
    }
  }

  private synchronized String token(boolean renew) {
    Instant now = clock.instant();

    if (!renew && token != null && tokenIssuedAt.plus(TOKEN_REUSE).isAfter(now)) {
      return token;
    }

    LoginResponseDto response;
    try {
      response = restClient.post()
        .uri("/auth/login")
        .contentType(MediaType.APPLICATION_JSON)
        .body(new LoginRequestDto(properties.username(), properties.password()))
        .retrieve()
        .body(LoginResponseDto.class);
    } catch (HttpClientErrorException exception) {
      throw new BackendUnavailableException(
        "Cannot sign in to the backend as " + properties.username() + ": check BACKEND_USERNAME/BACKEND_PASSWORD",
        exception);
    }

    if (response == null || response.accessToken() == null) {
      throw new BackendUnavailableException("Backend returned no access token", null);
    }

    token = response.accessToken();
    tokenIssuedAt = now;
    return token;
  }
}
