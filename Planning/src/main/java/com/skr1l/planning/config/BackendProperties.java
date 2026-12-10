package com.skr1l.planning.config;

import jakarta.validation.constraints.NotBlank;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import java.time.Duration;

@Validated
@ConfigurationProperties(prefix = "backend")
public record BackendProperties(
  @NotBlank String baseUrl,
  @NotBlank String tokenUri,
  @NotBlank String clientId,
  @NotBlank String clientSecret,
  Duration connectTimeout,
  Duration readTimeout
) {

  public BackendProperties {
    connectTimeout = connectTimeout == null ? Duration.ofSeconds(5) : connectTimeout;
    readTimeout = readTimeout == null ? Duration.ofSeconds(30) : readTimeout;
  }
}
