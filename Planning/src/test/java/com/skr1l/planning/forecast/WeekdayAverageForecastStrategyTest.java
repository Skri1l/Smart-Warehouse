package com.skr1l.planning.forecast;

import com.skr1l.planning.client.dto.DailySalesDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class WeekdayAverageForecastStrategyTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 7); // Monday
  private final WeekdayAverageForecastStrategy strategy = new WeekdayAverageForecastStrategy();

  @Test
  void averagesTheSameWeekdayAndRoundsUp() {
    // Wednesdays before TODAY: Dec 2, Nov 25, Nov 18, Nov 11.
    SalesHistory history = new SalesHistory(TODAY.minusWeeks(4), TODAY, List.of(
      new DailySalesDto(LocalDate.of(2026, 12, 2), 31),
      new DailySalesDto(LocalDate.of(2026, 11, 25), 30),
      new DailySalesDto(LocalDate.of(2026, 11, 18), 30),
      new DailySalesDto(LocalDate.of(2026, 11, 11), 30),
      new DailySalesDto(LocalDate.of(2026, 12, 1), 500))); // a Tuesday, ignored

    DemandForecast forecast = strategy.forecast(LocalDate.of(2026, 12, 9), history);

    assertEquals(31, forecast.quantity());
    assertTrue(forecast.explanation().contains("4 Weds"), forecast.explanation());
  }

  @Test
  void daysWithoutSalesCountAsZero() {
    SalesHistory history = new SalesHistory(TODAY.minusWeeks(4), TODAY, List.of(
      new DailySalesDto(LocalDate.of(2026, 12, 2), 40)));

    assertEquals(10, strategy.forecast(LocalDate.of(2026, 12, 9), history).quantity());
  }

  @Test
  void noHistoryMeansNoForecast() {
    SalesHistory history = new SalesHistory(TODAY.minusWeeks(4), TODAY, List.of());

    DemandForecast forecast = strategy.forecast(LocalDate.of(2026, 12, 9), history);

    assertEquals(0, forecast.quantity());
    assertEquals("no sales history", forecast.explanation());
  }

  @Test
  void weekdayMissingFromShortHistoryMeansNoForecast() {
    SalesHistory history = new SalesHistory(TODAY.minusDays(1), TODAY, List.of(
      new DailySalesDto(TODAY.minusDays(1), 5)));

    assertEquals(0, strategy.forecast(LocalDate.of(2026, 12, 9), history).quantity());
  }

  @Test
  void singleSampleIsDescribedInSingular() {
    SalesHistory history = new SalesHistory(TODAY.minusWeeks(1), TODAY, List.of(
      new DailySalesDto(LocalDate.of(2026, 12, 2), 8)));

    DemandForecast forecast = strategy.forecast(LocalDate.of(2026, 12, 9), history);

    assertEquals(8, forecast.quantity());
    assertEquals("average of the last 1 Wed [8]", forecast.explanation());
  }
}
