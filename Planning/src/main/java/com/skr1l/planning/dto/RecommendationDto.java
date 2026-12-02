package com.skr1l.planning.dto;

import java.time.LocalDate;

/**
 * A purchase to make: order {@code quantity} of {@code sku} on {@code orderDate} so it arrives by {@code requiredBy}.
 */
public record RecommendationDto(
  String sku,
  int quantity,
  LocalDate orderDate,
  LocalDate requiredBy,
  String reason
) {
}
