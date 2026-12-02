package com.skr1l.backend.planning;

import com.skr1l.backend.logging.AppLogger;
import com.skr1l.backend.logging.LoggerFactory;
import com.skr1l.backend.planning.dto.DailySalesDto;
import com.skr1l.backend.planning.dto.PlanningImportResultDto;
import com.skr1l.backend.planning.dto.PlanningProductDto;
import com.skr1l.backend.planning.dto.PlanningRecommendationBatchDto;
import com.skr1l.backend.planning.dto.PlanningRecommendationDto;
import com.skr1l.backend.planning.dto.PlanningSnapshotDto;
import com.skr1l.backend.planning.dto.StockBatchDto;
import com.skr1l.backend.product.Product;
import com.skr1l.backend.product.repository.ProductRepository;
import com.skr1l.backend.replenishmentRecommendation.ReplenishmentRecommendation;
import com.skr1l.backend.replenishmentRecommendation.enums.RecommendationStatus;
import com.skr1l.backend.replenishmentRecommendation.repository.ReplenishmentRecommendationRepository;
import com.skr1l.backend.shelfStock.ShelfStock;
import com.skr1l.backend.shelfStock.enums.StockStatus;
import com.skr1l.backend.shelfStock.repository.ShelfStockRepository;
import com.skr1l.backend.stockMovement.StockMovement;
import com.skr1l.backend.stockMovement.enums.StockMovementType;
import com.skr1l.backend.stockMovement.repository.StockMovementRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Data exchange with the Planning service: gives it stock batches and sales history,
 * and stores the replenishment recommendations it calculates.
 */
@Service
@RequiredArgsConstructor
public class PlanningDataService {

  /** Moving goods between shelves or writing off spoiled goods is not demand. */
  static final Set<StockMovementType> NOT_SALES = Set.of(
    StockMovementType.TRANSFER_OUT, StockMovementType.WRITE_OFF);

  static final int MAX_HISTORY_DAYS = 366;

  private static final AppLogger log = LoggerFactory.getLogger(PlanningDataService.class);

  private final ProductRepository productRepository;
  private final ShelfStockRepository shelfStockRepository;
  private final StockMovementRepository stockMovementRepository;
  private final ReplenishmentRecommendationRepository recommendationRepository;
  private final Clock clock;

  @Transactional(readOnly = true)
  public PlanningSnapshotDto getSnapshot(List<String> skus, LocalDate historyFrom, LocalDate historyTo) {
    log.info("getPlanningSnapshot");

    Set<String> requested = normalizeSkus(skus);

    if (historyFrom == null || historyTo == null || !historyFrom.isBefore(historyTo)) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "historyFrom must be before historyTo");
    }
    if (ChronoUnit.DAYS.between(historyFrom, historyTo) > MAX_HISTORY_DAYS) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
        "History period must not exceed " + MAX_HISTORY_DAYS + " days");
    }

    Map<String, Product> productsBySku = productRepository.findBySkuIn(requested).stream()
      .collect(Collectors.toMap(Product::getSku, Function.identity()));

    Map<String, List<StockBatchDto>> batchesBySku = shelfStockRepository
      .findPlanningBatches(productsBySku.keySet(), StockStatus.ACTIVE).stream()
      .collect(Collectors.groupingBy(stock -> stock.getProduct().getSku(),
        Collectors.collectingAndThen(Collectors.toList(), PlanningDataService::mergeBatches)));

    Map<String, List<DailySalesDto>> salesBySku = stockMovementRepository
      .findOutflows(productsBySku.keySet(), historyFrom.atStartOfDay(), historyTo.atStartOfDay(), NOT_SALES)
      .stream()
      .collect(Collectors.groupingBy(movement -> movement.getProduct().getSku(),
        Collectors.collectingAndThen(Collectors.toList(), PlanningDataService::dailySales)));

    List<PlanningProductDto> products = new ArrayList<>();
    List<String> unknownSkus = new ArrayList<>();

    for (String sku : requested) {
      Product product = productsBySku.get(sku);

      if (product == null) {
        unknownSkus.add(sku);
        continue;
      }

      products.add(new PlanningProductDto(
        product.getId(),
        product.getSku(),
        product.getName(),
        product.getShelfLifeDays(),
        batchesBySku.getOrDefault(sku, List.of()),
        salesBySku.getOrDefault(sku, List.of())));
    }

    return new PlanningSnapshotDto(products, unknownSkus);
  }

  /**
   * Stores the result of a planning run. Recommendations a manager has already decided on
   * (anything but NEW) are never changed; open ones are created, updated or removed.
   */
  @Transactional
  public PlanningImportResultDto importRecommendations(PlanningRecommendationBatchDto batch) {
    log.info("importPlanningRecommendations");

    if (batch == null || batch.recommendations() == null) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "recommendations is null");
    }

    LocalDate today = LocalDate.now(clock);

    Set<String> plannedSkus = normalizeSkus(batch.skus());
    Map<Key, PlanningRecommendationDto> incoming = indexIncoming(batch.recommendations(), today);

    Set<String> allSkus = new LinkedHashSet<>(plannedSkus);
    incoming.keySet().forEach(key -> allSkus.add(key.sku()));

    Map<String, Product> productsBySku = productRepository.findBySkuIn(allSkus).stream()
      .collect(Collectors.toMap(Product::getSku, Function.identity()));

    List<String> unknownSkus = allSkus.stream()
      .filter(sku -> !productsBySku.containsKey(sku))
      .toList();

    Set<Long> plannedProductIds = plannedSkus.stream()
      .map(productsBySku::get)
      .filter(Objects::nonNull)
      .map(Product::getId)
      .collect(Collectors.toSet());

    Set<Long> productIds = productsBySku.values().stream()
      .map(Product::getId)
      .collect(Collectors.toSet());

    Map<Key, List<ReplenishmentRecommendation>> existing = productIds.isEmpty()
      ? Map.of()
      : recommendationRepository.findByProductIdInAndRequiredByGreaterThanEqual(productIds, today).stream()
        .collect(Collectors.groupingBy(r -> new Key(r.getProduct().getSku(), r.getRequiredBy())));

    int created = 0;
    int updated = 0;
    int skipped = 0;
    int removed = 0;

    for (Map.Entry<Key, PlanningRecommendationDto> entry : incoming.entrySet()) {
      Product product = productsBySku.get(entry.getKey().sku());

      if (product == null) {
        continue;
      }

      PlanningRecommendationDto dto = entry.getValue();
      List<ReplenishmentRecommendation> sameDay = existing.getOrDefault(entry.getKey(), List.of());

      if (sameDay.stream().anyMatch(r -> r.getStatus() != RecommendationStatus.NEW)) {
        skipped++;
        continue;
      }

      if (sameDay.isEmpty()) {
        ReplenishmentRecommendation recommendation = new ReplenishmentRecommendation();
        recommendation.setProduct(product);
        recommendation.setStatus(RecommendationStatus.NEW);
        recommendation.setCreatedAt(LocalDateTime.now(clock));
        apply(recommendation, dto);
        recommendationRepository.save(recommendation);
        created++;
        continue;
      }

      ReplenishmentRecommendation open = sameDay.getFirst();
      if (apply(open, dto)) {
        updated++;
      }

      // Older runs could have left duplicates for the same day; keep one.
      for (ReplenishmentRecommendation duplicate : sameDay.subList(1, sameDay.size())) {
        recommendationRepository.delete(duplicate);
        removed++;
      }
    }

    for (Map.Entry<Key, List<ReplenishmentRecommendation>> entry : existing.entrySet()) {
      if (incoming.containsKey(entry.getKey())) {
        continue;
      }

      for (ReplenishmentRecommendation recommendation : entry.getValue()) {
        if (recommendation.getStatus() == RecommendationStatus.NEW
          && plannedProductIds.contains(recommendation.getProduct().getId())) {

          recommendationRepository.delete(recommendation);
          removed++;
        }
      }
    }

    return new PlanningImportResultDto(created, updated, skipped, removed, unknownSkus);
  }

  private static boolean apply(ReplenishmentRecommendation recommendation, PlanningRecommendationDto dto) {
    boolean changed = !Integer.valueOf(dto.quantity()).equals(recommendation.getRecommendedQuantity())
      || !dto.orderDate().equals(recommendation.getOrderDate())
      || !dto.requiredBy().equals(recommendation.getRequiredBy())
      || !dto.reason().equals(recommendation.getReason());

    recommendation.setRecommendedQuantity(dto.quantity());
    recommendation.setOrderDate(dto.orderDate());
    recommendation.setRequiredBy(dto.requiredBy());
    recommendation.setReason(dto.reason());

    return changed;
  }

  private static Map<Key, PlanningRecommendationDto> indexIncoming(
    List<PlanningRecommendationDto> recommendations, LocalDate today) {

    Map<Key, PlanningRecommendationDto> incoming = new HashMap<>();

    for (PlanningRecommendationDto dto : recommendations) {
      if (dto == null || dto.sku() == null || dto.sku().isBlank()
        || dto.orderDate() == null || dto.requiredBy() == null) {

        throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Recommendation is incomplete");
      }
      if (dto.requiredBy().isBefore(today) || dto.orderDate().isAfter(dto.requiredBy())) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "Invalid dates for " + dto.sku() + ": order " + dto.orderDate() + ", required by " + dto.requiredBy());
      }

      Key key = new Key(dto.sku().trim(), dto.requiredBy());
      if (incoming.put(key, dto) != null) {
        throw new ResponseStatusException(HttpStatus.BAD_REQUEST,
          "Duplicate recommendation for " + key.sku() + " on " + key.requiredBy());
      }
    }

    return incoming;
  }

  private static Set<String> normalizeSkus(List<String> skus) {
    if (skus == null || skus.isEmpty() || skus.stream().anyMatch(sku -> sku == null || sku.isBlank())) {
      throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "skus must not be empty or contain blank values");
    }

    Set<String> normalized = new LinkedHashSet<>();
    skus.forEach(sku -> normalized.add(sku.trim()));
    return normalized;
  }

  private static List<StockBatchDto> mergeBatches(List<ShelfStock> stocks) {
    return stocks.stream()
      .collect(Collectors.groupingBy(ShelfStock::getExpirationDate, TreeMap::new,
        Collectors.summingInt(ShelfStock::getQuantity)))
      .entrySet().stream()
      .map(entry -> new StockBatchDto(entry.getValue(), entry.getKey()))
      .toList();
  }

  private static List<DailySalesDto> dailySales(List<StockMovement> movements) {
    return movements.stream()
      .collect(Collectors.groupingBy(movement -> movement.getCreatedAt().toLocalDate(), TreeMap::new,
        Collectors.summingInt(movement -> -movement.getQuantityDelta())))
      .entrySet().stream()
      .map(entry -> new DailySalesDto(entry.getKey(), entry.getValue()))
      .sorted(Comparator.comparing(DailySalesDto::date))
      .toList();
  }

  private record Key(String sku, LocalDate requiredBy) {
  }
}
