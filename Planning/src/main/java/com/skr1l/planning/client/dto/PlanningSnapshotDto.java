package com.skr1l.planning.client.dto;

import java.util.List;

public record PlanningSnapshotDto(List<PlanningProductDto> products, List<String> unknownSkus) {

  public PlanningSnapshotDto {
    products = products == null ? List.of() : List.copyOf(products);
    unknownSkus = unknownSkus == null ? List.of() : List.copyOf(unknownSkus);
  }
}
