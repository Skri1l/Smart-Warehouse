package com.skr1l.backend.planning.dto;

import java.time.LocalDate;

public record DailySalesDto(
  LocalDate date,
  int quantity
) {
}
