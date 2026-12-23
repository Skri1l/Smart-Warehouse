package com.skr1l.planning.client;

import com.skr1l.planning.client.dto.PlanningSnapshotDto;
import com.skr1l.planning.client.dto.RecommendationBatchDto;
import com.skr1l.planning.exception.BackendAccessDeniedException;
import com.skr1l.planning.exception.BackendUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withServerError;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BackendClientTest {

  private static final String SNAPSHOT_URL = "http://backend/planning/snapshot?sku=COLA"
    + "&historyFrom=2026-11-09&historyTo=2026-12-07";

  private static final String TOKEN = "Bearer user-token";

  private MockRestServiceServer server;
  private BackendClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://backend");
    server = MockRestServiceServer.bindTo(builder).build();
    client = new BackendClient(builder.build());
  }

  @Test
  void forwardsTheUserTokenToTheBackend() {
    server.expect(requestTo(SNAPSHOT_URL))
      .andExpect(header("Authorization", TOKEN))
      .andRespond(withSuccess("""
        {"products":[{"productId":1,"sku":"COLA","name":"Cola","shelfLifeDays":180,
          "batches":[{"quantity":130,"expirationDate":"2027-06-01"}],
          "salesHistory":[{"date":"2026-12-01","quantity":10}]}],"unknownSkus":[]}
        """, MediaType.APPLICATION_JSON));

    PlanningSnapshotDto snapshot = snapshot();

    assertEquals(130, snapshot.products().getFirst().batches().getFirst().quantity());
    assertEquals(LocalDate.of(2026, 12, 1), snapshot.products().getFirst().salesHistory().getFirst().date());
    server.verify();
  }

  @Test
  void savesRecommendationsWithTheUserToken() {
    server.expect(requestTo("http://backend/planning/recommendations"))
      .andExpect(method(HttpMethod.POST))
      .andExpect(header("Authorization", TOKEN))
      .andRespond(withSuccess("{\"created\":1,\"updated\":0,\"skipped\":0,\"removed\":0,\"unknownSkus\":[]}",
        MediaType.APPLICATION_JSON));

    client.saveRecommendations(TOKEN, new RecommendationBatchDto(List.of("COLA"), List.of()));
    server.verify();
  }

  @Test
  void reportsRejectedTokenAsUnauthorized() {
    server.expect(requestTo(SNAPSHOT_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

    BackendAccessDeniedException exception = assertThrows(BackendAccessDeniedException.class, this::snapshot);
    assertEquals(HttpStatus.UNAUTHORIZED, exception.getStatus());
  }

  @Test
  void explainsMissingRole() {
    server.expect(requestTo(SNAPSHOT_URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));

    BackendAccessDeniedException exception = assertThrows(BackendAccessDeniedException.class, this::snapshot);
    assertEquals(HttpStatus.FORBIDDEN, exception.getStatus());
    assertTrue(exception.getMessage().contains("MANAGER or ADMIN"), exception.getMessage());
  }

  @Test
  void reportsOtherBackendErrorsAsUnavailable() {
    server.expect(requestTo(SNAPSHOT_URL)).andRespond(withStatus(HttpStatus.BAD_REQUEST));

    assertThrows(BackendUnavailableException.class, this::snapshot);
  }

  private PlanningSnapshotDto snapshot() {
    return client.getSnapshot(TOKEN, List.of("COLA"), LocalDate.of(2026, 11, 9), LocalDate.of(2026, 12, 7));
  }

  @Test
  void reportsBackendFailureAsUnavailable() {
    server.expect(requestTo(SNAPSHOT_URL)).andRespond(withServerError());

    BackendUnavailableException exception = assertThrows(BackendUnavailableException.class, this::snapshot);
    assertTrue(exception.getMessage().contains("backend is unavailable"), exception.getMessage());
  }
}
