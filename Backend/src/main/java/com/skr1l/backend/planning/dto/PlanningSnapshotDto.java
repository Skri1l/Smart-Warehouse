package com.skr1l.backend.planning.dto;

import java.util.List;

public record PlanningSnapshotDto(
  List<PlanningProductDto> products,
  List<String> unknownSkus
) {
}
