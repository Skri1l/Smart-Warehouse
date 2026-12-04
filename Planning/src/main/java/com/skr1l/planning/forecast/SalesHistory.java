package com.skr1l.planning.forecast;

import com.skr1l.planning.client.dto.DailySalesDto;

import java.time.LocalDate;
import java.util.Collection;
import java.util.HashMap;
import java.util.Map;

/**
 * Daily sales of one product in {@code [from, to)}. A day inside the period without an entry sold nothing.
 */
public final class SalesHistory {

  private final LocalDate from;
  private final LocalDate to;
  private final Map<LocalDate, Integer> soldByDay = new HashMap<>();

  public SalesHistory(LocalDate from, LocalDate to, Collection<DailySalesDto> sales) {
    if (!from.isBefore(to)) {
      throw new IllegalArgumentException("from must be before to");
    }
    this.from = from;
    this.to = to;
    sales.stream()
      .filter(day -> !day.date().isBefore(from) && day.date().isBefore(to))
      .forEach(day -> soldByDay.merge(day.date(), day.quantity(), Integer::sum));
  }

  public LocalDate from() {
    return from;
  }

  /** Exclusive end of the period. */
  public LocalDate to() {
    return to;
  }

  public int soldOn(LocalDate day) {
    return soldByDay.getOrDefault(day, 0);
  }

  public boolean isEmpty() {
    return soldByDay.values().stream().allMatch(quantity -> quantity == 0);
  }
}
