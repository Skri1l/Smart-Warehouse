package com.skr1l.planning.config;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

/**
 * Planning settings.
 *
 * @param historyWeeks   how many past weeks of sales the forecast looks at
 * @param leadTimeDays   days between placing an order and the goods arriving
 * @param minHorizonDays the plan always looks at least this many days ahead, even without orders that far
 */
@Validated
@ConfigurationProperties(prefix = "planning")
public record PlanningProperties(
  @Min(1) @Max(52) int historyWeeks,
  @Min(0) @Max(60) int leadTimeDays,
  @Min(1) @Max(90) int minHorizonDays
) {
}
