package com.skr1l.planning.service;

import com.skr1l.planning.calculation.ReplenishmentCalculator;
import com.skr1l.planning.client.BackendClient;
import com.skr1l.planning.client.dto.ImportResultDto;
import com.skr1l.planning.client.dto.PlanningProductDto;
import com.skr1l.planning.client.dto.PlanningSnapshotDto;
import com.skr1l.planning.client.dto.RecommendationBatchDto;
import com.skr1l.planning.config.PlanningProperties;
import com.skr1l.planning.dto.PlanningRunDto;
import com.skr1l.planning.dto.ProductPlanDto;
import com.skr1l.planning.dto.RecommendationDto;
import com.skr1l.planning.excel.OrderLine;
import com.skr1l.planning.forecast.ForecastStrategy;
import com.skr1l.planning.forecast.SalesHistory;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

import java.time.Clock;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/**
 * Runs the planning: takes the order lines, loads stock and sales history from the Backend,
 * plans every product from tomorrow to the last order date (at least {@code minHorizonDays} ahead)
 * and stores the recommended purchases in the Backend.
 */
@Service
public class PlanningService {

  private static final Logger log = LoggerFactory.getLogger(PlanningService.class);

  private final BackendClient backendClient;
  private final ReplenishmentCalculator calculator;
  private final PlanningProperties properties;
  private final Clock clock;

  public PlanningService(BackendClient backendClient, ForecastStrategy forecastStrategy,
                         PlanningProperties properties, Clock clock) {
    this.backendClient = backendClient;
    this.calculator = new ReplenishmentCalculator(forecastStrategy, properties.leadTimeDays());
    this.properties = properties;
    this.clock = clock;
  }

  public PlanningRunDto run(List<OrderLine> lines, boolean dryRun, String authorization) {
    LocalDate today = LocalDate.now(clock);
    List<String> warnings = new ArrayList<>();

    List<OrderLine> futureLines = new ArrayList<>();
    for (OrderLine line : lines) {
      if (line.dateOfNeed().isAfter(today)) {
        futureLines.add(line);
      } else {
        warnings.add("Row " + line.rowNumber() + " ignored: " + line.dateOfNeed()
          + " is not after today, planning starts tomorrow");
      }
    }

    Map<String, List<OrderLine>> linesBySku = futureLines.stream()
      .collect(Collectors.groupingBy(OrderLine::sku, LinkedHashMap::new, Collectors.toList()));

    if (linesBySku.isEmpty()) {
      return new PlanningRunDto(today, today, false, List.of(), List.of(), warnings, null);
    }

    LocalDate horizonEnd = futureLines.stream()
      .map(OrderLine::dateOfNeed)
      .max(Comparator.naturalOrder())
      .filter(last -> last.isAfter(today.plusDays(properties.minHorizonDays())))
      .orElse(today.plusDays(properties.minHorizonDays()));

    LocalDate historyFrom = today.minusWeeks(properties.historyWeeks());
    PlanningSnapshotDto snapshot = backendClient.getSnapshot(authorization, linesBySku.keySet(), historyFrom, today);

    snapshot.unknownSkus().forEach(sku ->
      warnings.add("SKU " + sku + " is not in the warehouse catalogue and was not planned"));

    List<ProductPlanDto> plans = new ArrayList<>();
    for (PlanningProductDto product : snapshot.products()) {
      SalesHistory history = new SalesHistory(historyFrom, today, product.salesHistory());
      plans.add(calculator.plan(product, linesBySku.getOrDefault(product.sku(), List.of()),
        history, today, horizonEnd));
    }

    List<RecommendationDto> recommendations = plans.stream()
      .flatMap(plan -> plan.recommendations().stream())
      .sorted(Comparator.comparing(RecommendationDto::orderDate).thenComparing(RecommendationDto::sku))
      .toList();

    log.info("Planning run for {} products until {}: {} recommendations", plans.size(), horizonEnd,
      recommendations.size());

    if (dryRun || plans.isEmpty()) {
      return new PlanningRunDto(today, horizonEnd, false, recommendations, plans, warnings, null);
    }

    List<String> plannedSkus = plans.stream().map(ProductPlanDto::sku).toList();
    ImportResultDto saved = backendClient.saveRecommendations(authorization,
      new RecommendationBatchDto(plannedSkus, recommendations));

    return new PlanningRunDto(today, horizonEnd, true, recommendations, plans, warnings, saved);
  }
}
