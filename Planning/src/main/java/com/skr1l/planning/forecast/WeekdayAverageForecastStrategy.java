package com.skr1l.planning.forecast;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;

/**
 * Forecasts a day as the average of the same weekday in the history period, rounded up:
 * a Wednesday is predicted from the past Wednesdays, because sales usually depend on the day of the week.
 * Days without sales count as zero.
 */
public class WeekdayAverageForecastStrategy implements ForecastStrategy {

  @Override
  public DemandForecast forecast(LocalDate day, SalesHistory history) {
    DayOfWeek weekday = day.getDayOfWeek();
    String weekdayName = weekday.getDisplayName(TextStyle.SHORT, Locale.ENGLISH);

    List<Integer> samples = new ArrayList<>();
    for (LocalDate date = history.to().minusDays(1); !date.isBefore(history.from()); date = date.minusDays(1)) {
      if (date.getDayOfWeek() == weekday) {
        samples.add(history.soldOn(date));
      }
    }

    if (samples.isEmpty() || history.isEmpty()) {
      return new DemandForecast(0, "no sales history");
    }

    int total = samples.stream().mapToInt(Integer::intValue).sum();
    int average = (int) Math.ceil((double) total / samples.size());

    return new DemandForecast(average, "average of the last " + samples.size() + " " + weekdayName
      + (samples.size() == 1 ? "" : "s") + " " + samples);
  }
}
