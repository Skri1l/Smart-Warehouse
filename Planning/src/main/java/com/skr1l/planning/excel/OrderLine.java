package com.skr1l.planning.excel;

import java.time.LocalDate;

/** One row of the order file: {@code quantity} of {@code sku} is needed on {@code dateOfNeed}. */
public record OrderLine(
  int rowNumber,
  String orderNumber,
  String sku,
  String productName,
  int quantity,
  LocalDate dateOfNeed
) {
}
