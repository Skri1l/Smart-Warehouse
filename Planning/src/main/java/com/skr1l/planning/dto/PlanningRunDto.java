package com.skr1l.planning.dto;

import com.skr1l.planning.client.dto.ImportResultDto;

import java.time.LocalDate;
import java.util.List;

/**
 * Result of a planning run.
 *
 * @param runDate      the day the plan was made; planning starts the next day
 * @param horizonEnd   last planned day
 * @param saved        whether the recommendations were stored in the Backend (false for a dry run)
 * @param backendResult what the Backend did with them, {@code null} for a dry run
 * @param warnings     order lines or SKUs that were ignored, and why
 */
public record PlanningRunDto(
  LocalDate runDate,
  LocalDate horizonEnd,
  boolean saved,
  List<RecommendationDto> recommendations,
  List<ProductPlanDto> products,
  List<String> warnings,
  ImportResultDto backendResult
) {
}
