package com.skr1l.backend.planning.dto;

import java.time.LocalDate;

public record StockBatchDto(
  int quantity,
  LocalDate expirationDate
) {
}
