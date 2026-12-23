package com.skr1l.planning.forecast;

import com.skr1l.planning.client.dto.DailySalesDto;
import org.junit.jupiter.api.Test;

import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class SalesHistoryTest {

  private static final LocalDate FROM = LocalDate.of(2026, 12, 1);
  private static final LocalDate TO = LocalDate.of(2026, 12, 7);

  @Test
  void rejectsEmptyPeriod() {
    assertThrows(IllegalArgumentException.class, () -> new SalesHistory(FROM, FROM, List.of()));
  }

  @Test
  void sumsSalesOfOneDayAndIgnoresDaysOutsideThePeriod() {
    SalesHistory history = new SalesHistory(FROM, TO, List.of(
      new DailySalesDto(FROM, 3),
      new DailySalesDto(FROM, 4),
      new DailySalesDto(FROM.minusDays(1), 100),
      new DailySalesDto(TO, 100)));

    assertEquals(7, history.soldOn(FROM));
    assertEquals(0, history.soldOn(FROM.minusDays(1)));
    assertEquals(0, history.soldOn(TO));
    assertFalse(history.isEmpty());
  }

  @Test
  void zeroSalesMeanEmptyHistory() {
    assertTrue(new SalesHistory(FROM, TO, List.of(new DailySalesDto(FROM, 0))).isEmpty());
  }
}
