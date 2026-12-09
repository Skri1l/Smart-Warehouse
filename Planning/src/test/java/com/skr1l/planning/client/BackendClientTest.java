package com.skr1l.planning.client;

import com.skr1l.planning.client.dto.PlanningSnapshotDto;
import com.skr1l.planning.config.BackendProperties;
import com.skr1l.planning.exception.BackendUnavailableException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.client.MockRestServiceServer;
import org.springframework.web.client.RestClient;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.header;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.method;
import static org.springframework.test.web.client.match.MockRestRequestMatchers.requestTo;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withStatus;
import static org.springframework.test.web.client.response.MockRestResponseCreators.withSuccess;

class BackendClientTest {

  private static final String SNAPSHOT_URL = "http://backend/planning/snapshot?sku=COLA"
    + "&historyFrom=2026-11-09&historyTo=2026-12-07";

  private static final String TOKEN_URL = "http://keycloak/token";

  private MockRestServiceServer server;
  private BackendClient client;

  @BeforeEach
  void setUp() {
    RestClient.Builder builder = RestClient.builder().baseUrl("http://backend");
    server = MockRestServiceServer.bindTo(builder).build();
    client = new BackendClient(builder.build(),
      new BackendProperties("http://backend", TOKEN_URL, "planning", "secret", null, null), Clock.systemUTC());
  }

  @Test
  void signsInOnceAndSendsTheToken() {
    expectLogin("token-1");
    server.expect(requestTo(SNAPSHOT_URL))
      .andExpect(header("Authorization", "Bearer token-1"))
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
  void requestsNewTokenWhenTheTokenIsRejected() {
    expectLogin("old");
    server.expect(requestTo(SNAPSHOT_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));
    expectLogin("new");
    server.expect(requestTo(SNAPSHOT_URL))
      .andExpect(header("Authorization", "Bearer new"))
      .andRespond(withSuccess("{\"products\":[],\"unknownSkus\":[\"COLA\"]}", MediaType.APPLICATION_JSON));

    assertEquals(List.of("COLA"), snapshot().unknownSkus());
    server.verify();
  }

  @Test
  void explainsMissingRole() {
    expectLogin("token");
    server.expect(requestTo(SNAPSHOT_URL)).andRespond(withStatus(HttpStatus.FORBIDDEN));

    BackendUnavailableException exception = assertThrows(BackendUnavailableException.class, this::snapshot);
    assertTrue(exception.getMessage().contains("MANAGER or ADMIN"), exception.getMessage());
  }

  @Test
  void explainsWrongClientCredentials() {
    server.expect(requestTo(TOKEN_URL)).andRespond(withStatus(HttpStatus.UNAUTHORIZED));

    BackendUnavailableException exception = assertThrows(BackendUnavailableException.class, this::snapshot);
    assertTrue(exception.getMessage().contains("BACKEND_CLIENT_SECRET"), exception.getMessage());
  }

  private PlanningSnapshotDto snapshot() {
    return client.getSnapshot(List.of("COLA"), LocalDate.of(2026, 11, 9), LocalDate.of(2026, 12, 7));
  }

  private void expectLogin(String token) {
    server.expect(requestTo(TOKEN_URL))
      .andExpect(method(HttpMethod.POST))
      .andRespond(withSuccess("{\"access_token\":\"" + token + "\",\"expires_in\":300}", MediaType.APPLICATION_JSON));
  }
}
