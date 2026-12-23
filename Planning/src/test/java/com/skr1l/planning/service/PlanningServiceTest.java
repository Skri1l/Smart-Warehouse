package com.skr1l.planning.service;

import com.skr1l.planning.client.BackendClient;
import com.skr1l.planning.client.dto.ImportResultDto;
import com.skr1l.planning.client.dto.PlanningProductDto;
import com.skr1l.planning.client.dto.PlanningSnapshotDto;
import com.skr1l.planning.client.dto.RecommendationBatchDto;
import com.skr1l.planning.client.dto.StockBatchDto;
import com.skr1l.planning.config.PlanningProperties;
import com.skr1l.planning.dto.PlanningRunDto;
import com.skr1l.planning.excel.OrderLine;
import com.skr1l.planning.forecast.WeekdayAverageForecastStrategy;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import java.time.Clock;
import java.time.LocalDate;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class PlanningServiceTest {

  private static final LocalDate TODAY = LocalDate.of(2026, 12, 7);

  private static final String TOKEN = "Bearer user-token";

  private final BackendClient backend = mock(BackendClient.class);
  private PlanningService service;

  @BeforeEach
  void setUp() {
    Clock clock = Clock.fixed(TODAY.atStartOfDay().toInstant(ZoneOffset.UTC), ZoneOffset.UTC);
    service = new PlanningService(backend, new WeekdayAverageForecastStrategy(),
      new PlanningProperties(4, 1, 7), clock);
  }

  @Test
  void plansAtLeastTheMinimumHorizonAndSavesRecommendations() {
    when(backend.getSnapshot(eq(TOKEN), eq(Set.of("COLA")), eq(TODAY.minusWeeks(4)), eq(TODAY)))
      .thenReturn(snapshot(List.of("GHOST")));
    when(backend.saveRecommendations(eq(TOKEN), any())).thenReturn(new ImportResultDto(1, 0, 0, 0, List.of()));

    PlanningRunDto run = service.run(List.of(
      line(2, "COLA", 150, TODAY.plusDays(3)),
      line(3, "COLA", 5, TODAY)), false, TOKEN);

    assertEquals(TODAY.plusDays(7), run.horizonEnd());
    assertTrue(run.saved());
    assertEquals(20, run.recommendations().getFirst().quantity());
    assertTrue(run.warnings().stream().anyMatch(warning -> warning.startsWith("Row 3 ignored")));
    assertTrue(run.warnings().stream().anyMatch(warning -> warning.contains("GHOST")));

    ArgumentCaptor<RecommendationBatchDto> saved = ArgumentCaptor.forClass(RecommendationBatchDto.class);
    verify(backend).saveRecommendations(eq(TOKEN), saved.capture());
    assertEquals(List.of("COLA"), saved.getValue().skus());
  }

  @Test
  void dryRunDoesNotSave() {
    when(backend.getSnapshot(any(), any(), any(), any())).thenReturn(snapshot(List.of()));

    PlanningRunDto run = service.run(List.of(line(2, "COLA", 150, TODAY.plusDays(10))), true, TOKEN);

    assertEquals(TODAY.plusDays(10), run.horizonEnd());
    assertFalse(run.saved());
    assertNull(run.backendResult());
    verify(backend, never()).saveRecommendations(any(), any());
  }

  @Test
  void onlyPastLinesMeansNothingToPlan() {
    PlanningRunDto run = service.run(List.of(line(2, "COLA", 1, TODAY.minusDays(1))), false, TOKEN);

    assertTrue(run.recommendations().isEmpty());
    verify(backend, never()).getSnapshot(any(), any(), any(), any());
  }

  private static PlanningSnapshotDto snapshot(List<String> unknown) {
    return new PlanningSnapshotDto(List.of(new PlanningProductDto(1L, "COLA", "Coca-Cola", 180,
      List.of(new StockBatchDto(130, TODAY.plusMonths(6))), List.of())), unknown);
  }

  private static OrderLine line(int row, String sku, int quantity, LocalDate date) {
    return new OrderLine(row, "B-" + row, sku, "Coca-Cola", quantity, date);
  }

  @Test
  void nothingIsSavedWhenNoSkuIsKnown() {
    when(backend.getSnapshot(any(), any(), any(), any()))
      .thenReturn(new PlanningSnapshotDto(List.of(), List.of("GHOST")));

    PlanningRunDto run = service.run(List.of(line(2, "GHOST", 1, TODAY.plusDays(1))), false, TOKEN);

    assertFalse(run.saved());
    assertTrue(run.products().isEmpty());
    verify(backend, never()).saveRecommendations(any(), any());
  }
}
