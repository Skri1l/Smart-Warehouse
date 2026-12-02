package com.skr1l.backend.planning.dto;

import java.time.LocalDate;

/** Units of a product that left the shelves on one day. Days without sales are omitted. */
public record DailySalesDto(
  LocalDate date,
  int quantity
) {
}
