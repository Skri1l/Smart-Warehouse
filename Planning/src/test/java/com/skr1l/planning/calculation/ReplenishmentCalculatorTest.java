package com.skr1l.planning.calculation;

import com.skr1l.planning.client.dto.DailySalesDto;
import com.skr1l.planning.client.dto.PlanningProductDto;
import com.skr1l.planning.client.dto.StockBatchDto;
import com.skr1l.planning.dto.DayPlanDto;
import com.skr1l.planning.dto.ProductPlanDto;
import com.skr1l.planning.dto.RecommendationDto;
import com.skr1l.planning.excel.OrderLine;
import com.skr1l.planning.forecast.SalesHistory;
import com.skr1l.planning.forecast.WeekdayAverageForecastStrategy;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

class ReplenishmentCalculatorTest {

  /** A Monday. */
  private static final LocalDate MONDAY = LocalDate.of(2026, 12, 7);
  private static final LocalDate TUESDAY = MONDAY.plusDays(1);
  private static final LocalDate WEDNESDAY = MONDAY.plusDays(2);
  private static final LocalDate THURSDAY = MONDAY.plusDays(3);

  private final ReplenishmentCalculator calculator =
    new ReplenishmentCalculator(new WeekdayAverageForecastStrategy(), 1);

  @Test
  void cafeExampleForecastsEmptyDaysAndOrdersTheDayBefore() {
    // Last 4 weeks: Tuesdays sold 10, Wednesdays 30, Thursdays 20. Stock: 130 cans.
    SalesHistory history = history(sales(DayOfWeek.TUESDAY, 10), sales(DayOfWeek.WEDNESDAY, 30),
      sales(DayOfWeek.THURSDAY, 20));
    PlanningProductDto cola = product(new StockBatchDto(130, MONDAY.plusMonths(6)));
    List<OrderLine> banquet = List.of(order("B-17", 100, THURSDAY));

    ProductPlanDto plan = calculator.plan(cola, banquet, history, MONDAY, THURSDAY);

    assertEquals(List.of(
      new DayPlanDto(TUESDAY, 130, 0, 0, 10, 0),
      new DayPlanDto(WEDNESDAY, 120, 0, 0, 30, 0),
      new DayPlanDto(THURSDAY, 90, 0, 100, 20, 30)), plan.days());

    RecommendationDto recommendation = plan.recommendations().getFirst();
    assertEquals(1, plan.recommendations().size());
    assertEquals(30, recommendation.quantity());
    assertEquals(WEDNESDAY, recommendation.orderDate());
    assertEquals(THURSDAY, recommendation.requiredBy());
    assertTrue(recommendation.reason().contains("ordered 100 [B-17]"), recommendation.reason());
    assertTrue(recommendation.reason().contains("forecast 20"), recommendation.reason());
  }

  @Test
  void stockIsUsableOnItsExpirationDateAndGoneTheDayAfter() {
    SalesHistory history = history();
    PlanningProductDto milk = product(new StockBatchDto(50, TUESDAY));

    ProductPlanDto plan = calculator.plan(milk,
      List.of(order("A", 50, TUESDAY), order("B", 10, WEDNESDAY)), history, MONDAY, WEDNESDAY);

    assertEquals(new DayPlanDto(TUESDAY, 50, 0, 50, 0, 0), plan.days().get(0));
    assertEquals(new DayPlanDto(WEDNESDAY, 0, 0, 10, 0, 10), plan.days().get(1));
  }

  @Test
  void expiredGoodsAreNotCountedAndUsedOldestFirst() {
    SalesHistory history = history();
    PlanningProductDto yogurt = product(
      new StockBatchDto(30, TUESDAY),
      new StockBatchDto(20, MONDAY.plusMonths(1)));

    // Tuesday uses 10 of the batch expiring Tuesday; the other 20 of it spoil before Wednesday.
    ProductPlanDto plan = calculator.plan(yogurt,
      List.of(order("A", 10, TUESDAY), order("B", 35, WEDNESDAY)), history, MONDAY, WEDNESDAY);

    assertEquals(new DayPlanDto(WEDNESDAY, 20, 20, 35, 0, 15), plan.days().get(1));
    RecommendationDto recommendation = plan.recommendations().getFirst();
    assertEquals(15, recommendation.quantity());
    assertTrue(recommendation.reason().contains("20 units expire"), recommendation.reason());
  }

  @Test
  void everyShortDayGetsItsOwnPurchase() {
    SalesHistory history = history(sales(DayOfWeek.TUESDAY, 10), sales(DayOfWeek.WEDNESDAY, 10));
    PlanningProductDto cola = product(new StockBatchDto(5, null));

    ProductPlanDto plan = calculator.plan(cola, List.of(), history, MONDAY, WEDNESDAY);

    assertEquals(List.of(5, 10), plan.recommendations().stream().map(RecommendationDto::quantity).toList());
    assertEquals(List.of(MONDAY, TUESDAY),
      plan.recommendations().stream().map(RecommendationDto::orderDate).toList());
  }

  @Test
  void orderThatCannotArriveInTimeIsPlacedTodayAndMarkedLate() {
    ReplenishmentCalculator slowSupplier = new ReplenishmentCalculator(new WeekdayAverageForecastStrategy(), 3);

    ProductPlanDto plan = slowSupplier.plan(product(), List.of(order("A", 5, TUESDAY)), history(),
      MONDAY, TUESDAY);

    RecommendationDto recommendation = plan.recommendations().getFirst();
    assertEquals(MONDAY, recommendation.orderDate());
    assertTrue(recommendation.reason().contains("late"), recommendation.reason());
  }

  @Test
  void noShortageNoRecommendation() {
    ProductPlanDto plan = calculator.plan(product(new StockBatchDto(500, null)),
      List.of(order("A", 100, THURSDAY)), history(sales(DayOfWeek.THURSDAY, 20)), MONDAY, THURSDAY);

    assertTrue(plan.recommendations().isEmpty());
  }

  private static PlanningProductDto product(StockBatchDto... batches) {
    return new PlanningProductDto(1L, "COLA", "Coca-Cola", 180, List.of(batches), List.of());
  }

  private static OrderLine order(String number, int quantity, LocalDate date) {
    return new OrderLine(2, number, "COLA", "Coca-Cola", quantity, date);
  }

  /** The same quantity on every {@code weekday} of the 4 weeks before {@link #MONDAY}. */
  private static List<DailySalesDto> sales(DayOfWeek weekday, int quantity) {
    List<DailySalesDto> sales = new ArrayList<>();
    for (LocalDate day = MONDAY.minusWeeks(4); day.isBefore(MONDAY); day = day.plusDays(1)) {
      if (day.getDayOfWeek() == weekday) {
        sales.add(new DailySalesDto(day, quantity));
      }
    }
    return sales;
  }

  @SafeVarargs
  private static SalesHistory history(List<DailySalesDto>... sales) {
    List<DailySalesDto> all = new ArrayList<>();
    for (List<DailySalesDto> part : sales) {
      all.addAll(part);
    }
    return new SalesHistory(MONDAY.minusWeeks(4), MONDAY, all);
  }

  @Test
  void negativeLeadTimeIsRejected() {
    assertThrows(IllegalArgumentException.class,
      () -> new ReplenishmentCalculator(new WeekdayAverageForecastStrategy(), -1));
  }

  @Test
  void emptyBatchesAreIgnored() {
    ProductPlanDto plan = calculator.plan(product(new StockBatchDto(0, null)),
      List.of(order("A", 5, TUESDAY)), history(), MONDAY, TUESDAY);

    assertEquals(new DayPlanDto(TUESDAY, 0, 0, 5, 0, 5), plan.days().getFirst());
  }

  @Test
  void reasonListsOnlyTheFirstFiveOrderNumbers() {
    List<OrderLine> orders = IntStream.rangeClosed(1, 6)
      .mapToObj(number -> order("A" + number, 1, TUESDAY))
      .toList();

    String reason = calculator.plan(product(), orders, history(), MONDAY, TUESDAY)
      .recommendations().getFirst().reason();

    assertTrue(reason.contains("[A1, A2, A3, A4, A5, ...]"), reason);
  }

  @Test
  void reasonSkipsMissingOrderNumbers() {
    String reason = calculator.plan(product(), List.of(order(null, 1, TUESDAY), order(" ", 1, TUESDAY)),
      history(), MONDAY, TUESDAY).recommendations().getFirst().reason();

    assertTrue(reason.contains("ordered 2 + forecast 0"), reason);
  }

  @Test
  void tooLongReasonIsShortened() {
    String reason = calculator.plan(product(), List.of(order("A".repeat(1200), 1, TUESDAY)),
      history(), MONDAY, TUESDAY).recommendations().getFirst().reason();

    assertEquals(1000, reason.length());
    assertTrue(reason.endsWith("..."), reason);
  }
}
