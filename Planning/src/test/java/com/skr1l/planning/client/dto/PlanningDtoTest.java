package com.skr1l.planning.client.dto;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class PlanningDtoTest {

  @Test
  void missingListsBecomeEmpty() {
    PlanningSnapshotDto snapshot = new PlanningSnapshotDto(null, null);
    PlanningProductDto product = new PlanningProductDto(1L, "COLA", "Coca-Cola", null, null, null);

    assertEquals(List.of(), snapshot.products());
    assertEquals(List.of(), snapshot.unknownSkus());
    assertEquals(List.of(), product.batches());
    assertEquals(List.of(), product.salesHistory());
  }
}
