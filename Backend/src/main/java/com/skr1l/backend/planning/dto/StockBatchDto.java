package com.skr1l.backend.planning.dto;

import java.time.LocalDate;

/** A stock batch the planner can use. The batch is usable up to and including {@code expirationDate}. */
public record StockBatchDto(
  int quantity,
  LocalDate expirationDate
) {
}
