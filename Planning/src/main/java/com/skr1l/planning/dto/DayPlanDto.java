package com.skr1l.planning.dto;

import java.time.LocalDate;

/**
 * How one product is expected to move on one day.
 *
 * @param stockAtStart usable stock in the morning, after expired goods are removed
 * @param expired      units whose expiration date was the day before, so they cannot be used any more
 * @param ordered      units customers ordered for this day (from the order file)
 * @param forecast     regular sales expected on this day
 * @param shortage     units missing; a purchase is recommended for them
 */
public record DayPlanDto(
  LocalDate date,
  int stockAtStart,
  int expired,
  int ordered,
  int forecast,
  int shortage
) {
}
