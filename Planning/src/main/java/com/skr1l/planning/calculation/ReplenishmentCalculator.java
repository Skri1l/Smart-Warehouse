package com.skr1l.planning.calculation;

import com.skr1l.planning.client.dto.PlanningProductDto;
import com.skr1l.planning.client.dto.StockBatchDto;
import com.skr1l.planning.dto.DayPlanDto;
import com.skr1l.planning.dto.ProductPlanDto;
import com.skr1l.planning.dto.RecommendationDto;
import com.skr1l.planning.excel.OrderLine;
import com.skr1l.planning.forecast.DemandForecast;
import com.skr1l.planning.forecast.ForecastStrategy;
import com.skr1l.planning.forecast.SalesHistory;

import java.time.LocalDate;
import java.time.format.TextStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.TreeMap;
import java.util.stream.Collectors;

/**
 * Plans one product day by day, starting tomorrow.
 *
 * <p>Every day: goods whose expiration date has passed are removed (a batch expiring on the 30th can
 * still be used on the 30th), then the day's demand is taken from stock, oldest expiration first.
 * Demand = units ordered in the order file + regular sales predicted by the {@link ForecastStrategy}.
 * If stock is not enough, a purchase of the missing units is recommended, placed {@code leadTimeDays}
 * before the day so it arrives in time.
 */
public class ReplenishmentCalculator {

  private static final int MAX_LISTED_ORDERS = 5;
  private static final int MAX_REASON_LENGTH = 1000;

  private final ForecastStrategy forecastStrategy;
  private final int leadTimeDays;

  public ReplenishmentCalculator(ForecastStrategy forecastStrategy, int leadTimeDays) {
    if (leadTimeDays < 0) {
      throw new IllegalArgumentException("leadTimeDays must not be negative");
    }
    this.forecastStrategy = forecastStrategy;
    this.leadTimeDays = leadTimeDays;
  }

  public ProductPlanDto plan(PlanningProductDto product, List<OrderLine> orders, SalesHistory history,
                             LocalDate today, LocalDate horizonEnd) {

    List<Batch> batches = product.batches().stream()
      .filter(batch -> batch.quantity() > 0)
      .map(Batch::new)
      .sorted(Comparator.comparing(Batch::usableUntil))
      .collect(Collectors.toCollection(ArrayList::new));

    Map<LocalDate, List<OrderLine>> ordersByDay = orders.stream()
      .collect(Collectors.groupingBy(OrderLine::dateOfNeed, TreeMap::new, Collectors.toList()));

    List<DayPlanDto> days = new ArrayList<>();
    List<RecommendationDto> recommendations = new ArrayList<>();
    int expiredSinceLastPurchase = 0;

    for (LocalDate day = today.plusDays(1); !day.isAfter(horizonEnd); day = day.plusDays(1)) {
      int expired = removeExpired(batches, day);
      expiredSinceLastPurchase += expired;

      int stockAtStart = batches.stream().mapToInt(batch -> batch.quantity).sum();

      List<OrderLine> dayOrders = ordersByDay.getOrDefault(day, List.of());
      int ordered = dayOrders.stream().mapToInt(OrderLine::quantity).sum();
      DemandForecast forecast = forecastStrategy.forecast(day, history);

      int shortage = take(batches, ordered + forecast.quantity());

      days.add(new DayPlanDto(day, stockAtStart, expired, ordered, forecast.quantity(), shortage));

      if (shortage > 0) {
        recommendations.add(recommend(product.sku(), day, today, shortage, stockAtStart,
          dayOrders, forecast, expiredSinceLastPurchase));
        expiredSinceLastPurchase = 0;
        // The purchase arrives on this day and is used up the same day, so nothing is added to stock.
      }
    }

    return new ProductPlanDto(product.sku(), product.name(), days, recommendations);
  }

  private RecommendationDto recommend(String sku, LocalDate day, LocalDate today, int shortage, int stockAtStart,
                                      List<OrderLine> dayOrders, DemandForecast forecast, int expired) {

    LocalDate orderDate = day.minusDays(leadTimeDays);
    boolean late = orderDate.isBefore(today);
    if (late) {
      orderDate = today;
    }

    int ordered = dayOrders.stream().mapToInt(OrderLine::quantity).sum();

    StringBuilder reason = new StringBuilder()
      .append("Short of ").append(shortage).append(" on ").append(day)
      .append(" (").append(day.getDayOfWeek().getDisplayName(TextStyle.SHORT, Locale.ENGLISH)).append("): ")
      .append("need ").append(ordered + forecast.quantity())
      .append(" = ordered ").append(ordered).append(describeOrders(dayOrders))
      .append(" + forecast ").append(forecast.quantity()).append(" (").append(forecast.explanation()).append(")")
      .append(", usable stock ").append(stockAtStart).append('.');

    if (expired > 0) {
      reason.append(' ').append(expired).append(" units expire before this day and cannot be used.");
    }

    reason.append(" Order on ").append(orderDate)
      .append(" (lead time ").append(leadTimeDays).append(leadTimeDays == 1 ? " day)." : " days).");

    if (late) {
      reason.append(" The order is late: it may not arrive in time.");
    }

    String text = reason.length() > MAX_REASON_LENGTH
      ? reason.substring(0, MAX_REASON_LENGTH - 3) + "..."
      : reason.toString();

    return new RecommendationDto(sku, shortage, orderDate, day, text);
  }

  private static String describeOrders(List<OrderLine> orders) {
    List<String> numbers = orders.stream()
      .map(OrderLine::orderNumber)
      .filter(number -> number != null && !number.isBlank())
      .distinct()
      .toList();

    if (numbers.isEmpty()) {
      return "";
    }

    String listed = String.join(", ", numbers.subList(0, Math.min(numbers.size(), MAX_LISTED_ORDERS)));
    return " [" + listed + (numbers.size() > MAX_LISTED_ORDERS ? ", ..." : "") + "]";
  }

  /** Removes goods that are no longer usable on {@code day} and returns how many units that were. */
  private static int removeExpired(List<Batch> batches, LocalDate day) {
    int expired = 0;
    Iterator<Batch> iterator = batches.iterator();

    while (iterator.hasNext()) {
      Batch batch = iterator.next();
      if (batch.usableUntil.isBefore(day)) {
        expired += batch.quantity;
        iterator.remove();
      }
    }
    return expired;
  }

  /** Takes {@code demand} units, the ones expiring first first, and returns how many were missing. */
  private static int take(List<Batch> batches, int demand) {
    int missing = demand;
    Iterator<Batch> iterator = batches.iterator();

    while (missing > 0 && iterator.hasNext()) {
      Batch batch = iterator.next();
      int used = Math.min(batch.quantity, missing);
      batch.quantity -= used;
      missing -= used;

      if (batch.quantity == 0) {
        iterator.remove();
      }
    }
    return missing;
  }

  private static final class Batch {

    private final LocalDate usableUntil;
    private int quantity;

    private Batch(StockBatchDto dto) {
      this.usableUntil = dto.expirationDate() == null ? LocalDate.MAX : dto.expirationDate();
      this.quantity = dto.quantity();
    }

    private LocalDate usableUntil() {
      return usableUntil;
    }
  }
}
