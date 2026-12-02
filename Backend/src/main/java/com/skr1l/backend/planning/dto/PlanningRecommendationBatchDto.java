package com.skr1l.backend.planning.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import java.util.List;

public record PlanningRecommendationBatchDto(
  @NotEmpty List<@NotBlank String> skus,
  @NotNull List<@Valid PlanningRecommendationDto> recommendations
) {
}
