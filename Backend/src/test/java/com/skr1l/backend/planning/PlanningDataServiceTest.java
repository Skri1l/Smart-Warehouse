package com.skr1l.backend.planning;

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
import com.skr1l.backend.stockMovement.repository.StockMovementRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.junit.jupiter.api.function.Executable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.stream.Stream;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyCollection;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.same;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class PlanningDataServiceTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

  @Mock
  private ProductRepository productRepository;
  @Mock
  private ShelfStockRepository shelfStockRepository;
  @Mock
  private StockMovementRepository stockMovementRepository;
  @Mock
  private ReplenishmentRecommendationRepository recommendationRepository;

  private PlanningDataService service;
  private Product cola;

  @BeforeEach
  void setUp() {
    Clock clock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    service = new PlanningDataService(productRepository, shelfStockRepository,
      stockMovementRepository, recommendationRepository, clock);

    cola = new Product();
    cola.setId(1L);
    cola.setSku("COLA");
    cola.setName("Coca-Cola");
    cola.setShelfLifeDays(180);
  }

  @Test
  void snapshotMergesBatchesSumsDailySalesAndListsUnknownSkus() {
    when(productRepository.findBySkuIn(any())).thenReturn(List.of(cola));
    when(shelfStockRepository.findPlanningBatches(anyCollection(), eq(StockStatus.ACTIVE))).thenReturn(List.of(
      stock(40, LocalDate.of(2026, 12, 20)),
      stock(60, LocalDate.of(2026, 12, 20)),
      stock(30, LocalDate.of(2026, 12, 9))));
    when(stockMovementRepository.findOutflows(anyCollection(), any(), any(), eq(PlanningDataService.NOT_SALES)))
      .thenReturn(List.of(
        outflow(-4, LocalDate.of(2026, 12, 1)),
        outflow(-6, LocalDate.of(2026, 12, 1)),
        outflow(-30, LocalDate.of(2026, 12, 2))));

    PlanningSnapshotDto snapshot = service.getSnapshot(
      List.of("COLA", "MISSING"), TODAY.minusWeeks(4), TODAY);

    assertEquals(List.of("MISSING"), snapshot.unknownSkus());
    PlanningProductDto product = snapshot.products().getFirst();
    assertEquals(180, product.shelfLifeDays());
    assertEquals(List.of(
      new StockBatchDto(30, LocalDate.of(2026, 12, 9)),
      new StockBatchDto(100, LocalDate.of(2026, 12, 20))), product.batches());
    assertEquals(List.of(
      new DailySalesDto(LocalDate.of(2026, 12, 1), 10),
      new DailySalesDto(LocalDate.of(2026, 12, 2), 30)), product.salesHistory());
  }

  @Test
  void snapshotRejectsInvalidHistoryPeriod() {
    assertThrows(ResponseStatusException.class,
      () -> service.getSnapshot(List.of("COLA"), TODAY, TODAY));
    assertThrows(ResponseStatusException.class,
      () -> service.getSnapshot(List.of("COLA"), TODAY.minusDays(400), TODAY));
    assertThrows(ResponseStatusException.class,
      () -> service.getSnapshot(List.of(), TODAY.minusDays(7), TODAY));
  }

  @Test
  void importCreatesNewRecommendation() {
    when(productRepository.findBySkuIn(any())).thenReturn(List.of(cola));
    when(recommendationRepository.findByProductIdInAndRequiredByGreaterThanEqual(any(), eq(TODAY)))
      .thenReturn(List.of());

    PlanningImportResultDto result = service.importRecommendations(batch(
      recommendation(30, TODAY.plusDays(2), TODAY.plusDays(3))));

    ArgumentCaptor<ReplenishmentRecommendation> saved = ArgumentCaptor.forClass(ReplenishmentRecommendation.class);
    verify(recommendationRepository).save(saved.capture());
    assertEquals(30, saved.getValue().getRecommendedQuantity());
    assertEquals(TODAY.plusDays(2), saved.getValue().getOrderDate());
    assertEquals(RecommendationStatus.NEW, saved.getValue().getStatus());
    assertEquals(new PlanningImportResultDto(1, 0, 0, 0, List.of()), result);
  }

  @Test
  void importUpdatesOpenRecommendationForSameDay() {
    ReplenishmentRecommendation open = existing(RecommendationStatus.NEW, TODAY.plusDays(3), 10);
    when(productRepository.findBySkuIn(any())).thenReturn(List.of(cola));
    when(recommendationRepository.findByProductIdInAndRequiredByGreaterThanEqual(any(), eq(TODAY)))
      .thenReturn(List.of(open));

    PlanningImportResultDto result = service.importRecommendations(batch(
      recommendation(30, TODAY.plusDays(2), TODAY.plusDays(3))));

    assertEquals(30, open.getRecommendedQuantity());
    verify(recommendationRepository, never()).save(any());
    assertEquals(new PlanningImportResultDto(0, 1, 0, 0, List.of()), result);
  }

  @Test
  void importNeverTouchesRecommendationsManagerDecidedOn() {
    ReplenishmentRecommendation approved = existing(RecommendationStatus.APPROVED, TODAY.plusDays(3), 10);
    when(productRepository.findBySkuIn(any())).thenReturn(List.of(cola));
    when(recommendationRepository.findByProductIdInAndRequiredByGreaterThanEqual(any(), eq(TODAY)))
      .thenReturn(List.of(approved));

    PlanningImportResultDto result = service.importRecommendations(batch(
      recommendation(30, TODAY.plusDays(2), TODAY.plusDays(3))));

    assertEquals(10, approved.getRecommendedQuantity());
    verify(recommendationRepository, never()).save(any());
    verify(recommendationRepository, never()).delete(any());
    assertEquals(new PlanningImportResultDto(0, 0, 1, 0, List.of()), result);
  }

  @Test
  void importRemovesOpenRecommendationsNoLongerNeeded() {
    ReplenishmentRecommendation stale = existing(RecommendationStatus.NEW, TODAY.plusDays(5), 10);
    when(productRepository.findBySkuIn(any())).thenReturn(List.of(cola));
    when(recommendationRepository.findByProductIdInAndRequiredByGreaterThanEqual(any(), eq(TODAY)))
      .thenReturn(List.of(stale));

    PlanningImportResultDto result = service.importRecommendations(batch());

    verify(recommendationRepository).delete(stale);
    assertEquals(new PlanningImportResultDto(0, 0, 0, 1, List.of()), result);
  }

  @Test
  void importReportsUnknownSkus() {
    when(productRepository.findBySkuIn(any())).thenReturn(List.of());

    PlanningImportResultDto result = service.importRecommendations(batch(
      recommendation(30, TODAY.plusDays(2), TODAY.plusDays(3))));

    verify(recommendationRepository, never()).save(any());
    assertEquals(List.of("COLA"), result.unknownSkus());
  }

  @Test
  void importRejectsDuplicatesAndInvalidDates() {
    assertThrows(ResponseStatusException.class, () -> service.importRecommendations(batch(
      recommendation(10, TODAY, TODAY.plusDays(1)),
      recommendation(20, TODAY, TODAY.plusDays(1)))));
    assertThrows(ResponseStatusException.class, () -> service.importRecommendations(batch(
      recommendation(10, TODAY.plusDays(3), TODAY.plusDays(1)))));
  }

  private PlanningRecommendationBatchDto batch(PlanningRecommendationDto... recommendations) {
    return new PlanningRecommendationBatchDto(List.of("COLA"), new ArrayList<>(List.of(recommendations)));
  }

  private PlanningRecommendationDto recommendation(int quantity, LocalDate orderDate, LocalDate requiredBy) {
    return new PlanningRecommendationDto("COLA", quantity, orderDate, requiredBy, "reason");
  }

  private ReplenishmentRecommendation existing(RecommendationStatus status, LocalDate requiredBy, int quantity) {
    ReplenishmentRecommendation recommendation = new ReplenishmentRecommendation();
    recommendation.setId(5L);
    recommendation.setProduct(cola);
    recommendation.setStatus(status);
    recommendation.setRequiredBy(requiredBy);
    recommendation.setOrderDate(requiredBy.minusDays(1));
    recommendation.setRecommendedQuantity(quantity);
    recommendation.setReason("old");
    return recommendation;
  }

  private ShelfStock stock(int quantity, LocalDate expirationDate) {
    ShelfStock stock = new ShelfStock();
    stock.setProduct(cola);
    stock.setQuantity(quantity);
    stock.setExpirationDate(expirationDate);
    stock.setStatus(StockStatus.ACTIVE);
    return stock;
  }

  private StockMovement outflow(int delta, LocalDate day) {
    StockMovement movement = new StockMovement();
    movement.setProduct(cola);
    movement.setQuantityDelta(delta);
    movement.setCreatedAt(day.atTime(12, 0));
    return movement;
  }

  @Test
  void snapshotRejectsMissingDatesAndInvalidSkus() {
    LocalDate from = TODAY.minusDays(7);

    assertBadRequest(() -> service.getSnapshot(List.of("COLA"), null, TODAY));
    assertBadRequest(() -> service.getSnapshot(List.of("COLA"), from, null));
    assertBadRequest(() -> service.getSnapshot(null, from, TODAY));
    assertBadRequest(() -> service.getSnapshot(Arrays.asList("COLA", null), from, TODAY));
    assertBadRequest(() -> service.getSnapshot(List.of("COLA", " "), from, TODAY));
  }

  @Test
  void importRejectsMissingBatchOrRecommendations() {
    assertBadRequest(() -> service.importRecommendations(null));
    assertBadRequest(() -> service.importRecommendations(new PlanningRecommendationBatchDto(List.of("COLA"), null)));
  }

  @ParameterizedTest
  @MethodSource("invalidRecommendations")
  void importRejectsIncompleteOrOutdatedRecommendation(PlanningRecommendationDto recommendation) {
    assertBadRequest(() -> service.importRecommendations(
      new PlanningRecommendationBatchDto(List.of("COLA"), Collections.singletonList(recommendation))));
    verifyNoInteractions(recommendationRepository);
  }

  static Stream<PlanningRecommendationDto> invalidRecommendations() {
    LocalDate day = TODAY.plusDays(1);
    return Stream.of(
      null,
      new PlanningRecommendationDto(null, 10, day, day, "reason"),
      new PlanningRecommendationDto(" ", 10, day, day, "reason"),
      new PlanningRecommendationDto("COLA", 10, null, day, "reason"),
      new PlanningRecommendationDto("COLA", 10, day, null, "reason"),
      new PlanningRecommendationDto("COLA", 10, TODAY.minusDays(2), TODAY.minusDays(1), "reason"));
  }

  @Test
  void importDoesNotCountUnchangedRecommendationAsUpdated() {
    LocalDate day = TODAY.plusDays(3);
    stubExisting(existing(RecommendationStatus.NEW, day, 10));

    PlanningImportResultDto result = service.importRecommendations(batch(
      new PlanningRecommendationDto("COLA", 10, day.minusDays(1), day, "old")));

    assertEquals(new PlanningImportResultDto(0, 0, 0, 0, List.of()), result);
  }

  @Test
  void importUpdatesRecommendationWhenOnlyOrderDateChanged() {
    LocalDate day = TODAY.plusDays(3);
    ReplenishmentRecommendation open = existing(RecommendationStatus.NEW, day, 10);
    stubExisting(open);

    PlanningImportResultDto result = service.importRecommendations(batch(
      new PlanningRecommendationDto("COLA", 10, day.minusDays(2), day, "old")));

    assertEquals(day.minusDays(2), open.getOrderDate());
    assertEquals(new PlanningImportResultDto(0, 1, 0, 0, List.of()), result);
  }

  @Test
  void importUpdatesRecommendationWhenOnlyReasonChanged() {
    LocalDate day = TODAY.plusDays(3);
    ReplenishmentRecommendation open = existing(RecommendationStatus.NEW, day, 10);
    stubExisting(open);

    PlanningImportResultDto result = service.importRecommendations(batch(
      new PlanningRecommendationDto("COLA", 10, day.minusDays(1), day, "new reason")));

    assertEquals("new reason", open.getReason());
    assertEquals(new PlanningImportResultDto(0, 1, 0, 0, List.of()), result);
  }

  @Test
  void importRemovesDuplicatesOfOpenRecommendation() {
    LocalDate day = TODAY.plusDays(3);
    ReplenishmentRecommendation open = existing(RecommendationStatus.NEW, day, 10);
    ReplenishmentRecommendation duplicate = existing(RecommendationStatus.NEW, day, 20);
    stubExisting(open, duplicate);

    PlanningImportResultDto result = service.importRecommendations(batch(
      recommendation(30, day.minusDays(1), day)));

    assertEquals(30, open.getRecommendedQuantity());
    verify(recommendationRepository).delete(same(duplicate));
    verify(recommendationRepository, never()).delete(same(open));
    assertEquals(new PlanningImportResultDto(0, 1, 0, 1, List.of()), result);
  }

  @Test
  void importKeepsDecidedRecommendationsNoLongerNeeded() {
    stubExisting(existing(RecommendationStatus.APPROVED, TODAY.plusDays(5), 10));

    PlanningImportResultDto result = service.importRecommendations(batch());

    verify(recommendationRepository, never()).delete(any());
    assertEquals(new PlanningImportResultDto(0, 0, 0, 0, List.of()), result);
  }

  @Test
  void importKeepsOpenRecommendationsOfProductsThatWereNotPlanned() {
    LocalDate day = TODAY.plusDays(3);
    stubExisting(existing(RecommendationStatus.NEW, TODAY.plusDays(5), 10));

    PlanningImportResultDto result = service.importRecommendations(new PlanningRecommendationBatchDto(
      List.of("FANTA"), List.of(recommendation(30, day.minusDays(1), day))));

    verify(recommendationRepository, never()).delete(any());
    assertEquals(new PlanningImportResultDto(1, 0, 0, 0, List.of("FANTA")), result);
  }

  private void stubExisting(ReplenishmentRecommendation... recommendations) {
    when(productRepository.findBySkuIn(any())).thenReturn(List.of(cola));
    when(recommendationRepository.findByProductIdInAndRequiredByGreaterThanEqual(any(), eq(TODAY)))
      .thenReturn(List.of(recommendations));
  }

  private void assertBadRequest(Executable action) {
    assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ResponseStatusException.class, action).getStatusCode());
  }
}
