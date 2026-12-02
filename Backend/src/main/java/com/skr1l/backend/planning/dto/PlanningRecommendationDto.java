package com.skr1l.backend.planning.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.time.LocalDate;

/** One purchase the Planning service recommends. */
public record PlanningRecommendationDto(
  @NotBlank String sku,
  @Positive int quantity,
  @NotNull LocalDate orderDate,
  @NotNull LocalDate requiredBy,
  @NotBlank @Size(max = 1000) String reason
) {
}
