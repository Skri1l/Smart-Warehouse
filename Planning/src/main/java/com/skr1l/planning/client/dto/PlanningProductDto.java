package com.skr1l.planning.client.dto;

import java.util.List;

public record PlanningProductDto(
  Long productId,
  String sku,
  String name,
  Integer shelfLifeDays,
  List<StockBatchDto> batches,
  List<DailySalesDto> salesHistory
) {

  public PlanningProductDto {
    batches = batches == null ? List.of() : List.copyOf(batches);
    salesHistory = salesHistory == null ? List.of() : List.copyOf(salesHistory);
  }
}
