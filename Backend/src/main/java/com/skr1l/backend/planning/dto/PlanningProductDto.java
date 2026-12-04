package com.skr1l.backend.planning.dto;

import java.util.List;

public record PlanningProductDto(
  Long productId,
  String sku,
  String name,
  Integer shelfLifeDays,
  List<StockBatchDto> batches,
  List<DailySalesDto> salesHistory
) {
}
