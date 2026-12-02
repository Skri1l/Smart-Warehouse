package com.skr1l.planning.dto;

import java.util.List;

/** The day-by-day plan of one product and the purchases it needs. */
public record ProductPlanDto(
  String sku,
  String name,
  List<DayPlanDto> days,
  List<RecommendationDto> recommendations
) {
}
