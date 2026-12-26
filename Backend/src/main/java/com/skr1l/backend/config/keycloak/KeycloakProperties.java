package com.skr1l.backend.config.keycloak;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

@Validated
@ConfigurationProperties(prefix = "keycloak")
public record KeycloakProperties(
  @NotBlank String serverUrl,
  @NotBlank String issuerUri,
  @NotBlank String realm,
  @NotBlank String clientId,
  @NotBlank String clientSecret
) {

  public String jwkSetUri() {
    return realmUrl() + "/protocol/openid-connect/certs";
  }

  public String tokenUri() {
    return realmUrl() + "/protocol/openid-connect/token";
  }

  public String usersUri() {
    return adminUri() + "/users";
  }

  public String organizationsUri() {
    return adminUri() + "/organizations";
  }

  public String rolesUri() {
    return adminUri() + "/roles";
  }

  private String adminUri() {
    String base = serverUrl.endsWith("/") ? serverUrl.substring(0, serverUrl.length() - 1) : serverUrl;
    return base + "/admin/realms/" + realm;
  }

  private String realmUrl() {
    String base = serverUrl.endsWith("/") ? serverUrl.substring(0, serverUrl.length() - 1) : serverUrl;
    return base + "/realms/" + realm;
  }
}
