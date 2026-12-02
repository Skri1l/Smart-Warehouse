package com.skr1l.planning.forecast;

import java.time.LocalDate;

/**
 * Predicts regular sales of a product on a future day from its sales history.
 * Implementations can be swapped (for example for an ML model) without touching the planning logic.
 */
public interface ForecastStrategy {

  DemandForecast forecast(LocalDate day, SalesHistory history);
}
