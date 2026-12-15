package com.skr1l.planning.client;

import com.skr1l.planning.client.dto.ImportResultDto;
import com.skr1l.planning.client.dto.PlanningSnapshotDto;
import com.skr1l.planning.client.dto.RecommendationBatchDto;
import com.skr1l.planning.exception.BackendAccessDeniedException;
import com.skr1l.planning.exception.BackendUnavailableException;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.time.LocalDate;
import java.util.Collection;
import java.util.function.Supplier;

@Component
public class BackendClient {

  private final RestClient restClient;

  public BackendClient(RestClient backendRestClient) {
    this.restClient = backendRestClient;
  }

  public PlanningSnapshotDto getSnapshot(String authorization, Collection<String> skus,
                                         LocalDate historyFrom, LocalDate historyTo) {
    return call("load planning data", () -> restClient.get()
      .uri(builder -> builder.path("/planning/snapshot")
        .queryParam("sku", skus.toArray())
        .queryParam("historyFrom", historyFrom)
        .queryParam("historyTo", historyTo)
        .build())
      .header(HttpHeaders.AUTHORIZATION, authorization)
      .retrieve()
      .body(PlanningSnapshotDto.class));
  }

  public ImportResultDto saveRecommendations(String authorization, RecommendationBatchDto batch) {
    return call("save recommendations", () -> restClient.post()
      .uri("/planning/recommendations")
      .header(HttpHeaders.AUTHORIZATION, authorization)
      .contentType(MediaType.APPLICATION_JSON)
      .body(batch)
      .retrieve()
      .body(ImportResultDto.class));
  }

  private <T> T call(String action, Supplier<T> request) {
    try {
      return request.get();
    } catch (HttpClientErrorException exception) {
      if (exception.getStatusCode() == HttpStatus.UNAUTHORIZED) {
        throw new BackendAccessDeniedException(HttpStatus.UNAUTHORIZED,
          "Cannot " + action + ": the access token is missing, invalid or expired", exception);
      }
      if (exception.getStatusCode() == HttpStatus.FORBIDDEN) {
        throw new BackendAccessDeniedException(HttpStatus.FORBIDDEN,
          "Cannot " + action + ": the user needs the MANAGER or ADMIN role in a company", exception);
      }
      throw new BackendUnavailableException("Cannot " + action + ": backend answered "
        + exception.getStatusCode().value() + " " + exception.getResponseBodyAsString(), exception);
    } catch (RestClientException exception) {
      throw new BackendUnavailableException("Cannot " + action + ": backend is unavailable", exception);
    }
  }
}
