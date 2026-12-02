package com.skr1l.backend.planning.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

/**
 * Result of one planning run.
 *
 * @param skus            every SKU the run planned, including those that need nothing;
 *                        open (NEW) recommendations for these SKUs that the run no longer produces are removed
 * @param recommendations purchases the run recommends
 */
public record PlanningRecommendationBatchDto(
  @NotEmpty List<@NotBlank String> skus,
  @NotNull List<@Valid PlanningRecommendationDto> recommendations
) {
}
