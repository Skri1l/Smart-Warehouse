package com.skr1l.planning.client;

import com.skr1l.planning.client.dto.ImportResultDto;
import com.skr1l.planning.client.dto.PlanningSnapshotDto;
import com.skr1l.planning.client.dto.RecommendationBatchDto;
import com.skr1l.planning.client.dto.TokenResponseDto;
import com.skr1l.planning.config.BackendProperties;
import com.skr1l.planning.exception.BackendUnavailableException;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Collection;
import java.util.function.Function;

@Component
public class BackendClient {

  private static final Logger log = LoggerFactory.getLogger(BackendClient.class);

  private static final Duration EXPIRY_MARGIN = Duration.ofSeconds(30);
  private static final Duration DEFAULT_TOKEN_LIFETIME = Duration.ofMinutes(5);

  private final RestClient restClient;
  private final BackendProperties properties;
  private final Clock clock;

  private String token;
  private Instant tokenExpiresAt;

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
        log.info("Backend rejected the token, requesting a new one");
        return request.apply("Bearer " + token(true));
      }
    } catch (HttpClientErrorException exception) {
      if (exception.getStatusCode() == HttpStatus.FORBIDDEN) {
        throw new BackendUnavailableException("Cannot " + action
          + ": the planning service account needs the MANAGER or ADMIN role", exception);
      }
      throw new BackendUnavailableException("Cannot " + action + ": backend answered "
        + exception.getStatusCode().value() + " " + exception.getResponseBodyAsString(), exception);
    } catch (RestClientException exception) {
      throw new BackendUnavailableException("Cannot " + action + ": backend is unavailable", exception);
    }
  }

  private synchronized String token(boolean renew) {
    Instant now = clock.instant();

    if (!renew && token != null && tokenExpiresAt.minus(EXPIRY_MARGIN).isAfter(now)) {
      return token;
    }

    MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
    form.add("grant_type", "client_credentials");
    form.add("client_id", properties.clientId());
    form.add("client_secret", properties.clientSecret());

    TokenResponseDto response;
    try {
      response = restClient.post()
        .uri(properties.tokenUri())
        .contentType(MediaType.APPLICATION_FORM_URLENCODED)
        .body(form)
        .retrieve()
        .body(TokenResponseDto.class);
    } catch (HttpClientErrorException exception) {
      throw new BackendUnavailableException(
        "Cannot get a token for client " + properties.clientId() + ": check BACKEND_CLIENT_ID/BACKEND_CLIENT_SECRET",
        exception);
    } catch (RestClientException exception) {
      throw new BackendUnavailableException("Cannot get a token: identity provider is unavailable", exception);
    }

    if (response == null || response.accessToken() == null) {
      throw new BackendUnavailableException("Identity provider returned no access token", null);
    }

    Duration lifetime = response.expiresIn() == null ? DEFAULT_TOKEN_LIFETIME : Duration.ofSeconds(response.expiresIn());
    token = response.accessToken();
    tokenExpiresAt = now.plus(lifetime);
    return token;
  }
}
