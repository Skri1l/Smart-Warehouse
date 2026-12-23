package com.skr1l.planning.config;

import com.skr1l.planning.forecast.WeekdayAverageForecastStrategy;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.junit.jupiter.api.Test;

import java.time.Duration;
import java.time.ZoneId;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertInstanceOf;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class PlanningConfigTest {

  private final PlanningConfig config = new PlanningConfig();

  @Test
  void createsInfrastructureBeans() {
    assertEquals(ZoneId.systemDefault(), config.clock().getZone());
    assertInstanceOf(WeekdayAverageForecastStrategy.class, config.forecastStrategy());
    assertNotNull(config.backendRestClient(new BackendProperties("http://backend", null, null)));
  }

  @Test
  void backendTimeoutsHaveDefaults() {
    BackendProperties properties = new BackendProperties("http://backend", null, null);

    assertEquals(Duration.ofSeconds(5), properties.connectTimeout());
    assertEquals(Duration.ofSeconds(30), properties.readTimeout());
  }

  @Test
  void configuredBackendTimeoutsAreKept() {
    BackendProperties properties =
      new BackendProperties("http://backend", Duration.ofSeconds(1), Duration.ofSeconds(2));

    assertEquals(Duration.ofSeconds(1), properties.connectTimeout());
    assertEquals(Duration.ofSeconds(2), properties.readTimeout());
  }

  @Test
  void apiDocumentationRequiresBearerToken() {
    OpenAPI api = new OpenApiConfig().planningOpenApi();

    SecurityScheme scheme = api.getComponents().getSecuritySchemes().get(OpenApiConfig.BEARER_AUTH);
    assertEquals(SecurityScheme.Type.HTTP, scheme.getType());
    assertEquals("bearer", scheme.getScheme());
    assertNotNull(api.getSecurity().getFirst().get(OpenApiConfig.BEARER_AUTH));
  }
}
