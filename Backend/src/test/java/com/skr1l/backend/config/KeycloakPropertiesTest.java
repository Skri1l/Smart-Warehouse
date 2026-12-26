package com.skr1l.backend.config;

import com.skr1l.backend.config.keycloak.KeycloakProperties;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;

import static org.junit.jupiter.api.Assertions.assertEquals;

class KeycloakPropertiesTest {

  @ParameterizedTest
  @ValueSource(strings = {"http://keycloak", "http://keycloak/"})
  void urisShouldNotDependOnTrailingSlashOfServerUrl(String serverUrl) {
    var properties = new KeycloakProperties(serverUrl, "http://keycloak/realms/demo", "demo", "backend", "secret");

    assertEquals("http://keycloak/realms/demo/protocol/openid-connect/certs", properties.jwkSetUri());
    assertEquals("http://keycloak/realms/demo/protocol/openid-connect/token", properties.tokenUri());
    assertEquals("http://keycloak/admin/realms/demo/users", properties.usersUri());
    assertEquals("http://keycloak/admin/realms/demo/organizations", properties.organizationsUri());
    assertEquals("http://keycloak/admin/realms/demo/roles", properties.rolesUri());
  }
}
