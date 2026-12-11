package com.skr1l.planning.config;

import io.swagger.v3.oas.models.Components;
import io.swagger.v3.oas.models.OpenAPI;
import io.swagger.v3.oas.models.info.Info;
import io.swagger.v3.oas.models.security.SecurityRequirement;
import io.swagger.v3.oas.models.security.SecurityScheme;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

@Configuration
public class OpenApiConfig {

  public static final String BEARER_AUTH = "bearerAuth";

  @Bean
  public OpenAPI planningOpenApi() {
    return new OpenAPI()
      .info(new Info()
        .title("Smart Warehouse Planning API")
        .description("Demand forecast and replenishment planning")
        .version("0.0.1"))
      .components(new Components()
        .addSecuritySchemes(BEARER_AUTH, new SecurityScheme()
          .type(SecurityScheme.Type.HTTP)
          .scheme("bearer")
          .bearerFormat("JWT")
          .description("Access token from Backend POST /auth/login; the plan uses that user's company")))
      .addSecurityItem(new SecurityRequirement().addList(BEARER_AUTH));
  }
}
