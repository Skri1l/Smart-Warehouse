package com.skr1l.planning.client.dto;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

@JsonIgnoreProperties(ignoreUnknown = true)
public record TokenResponseDto(
  @JsonProperty("access_token") String accessToken,
  @JsonProperty("expires_in") Long expiresIn
) {
}
