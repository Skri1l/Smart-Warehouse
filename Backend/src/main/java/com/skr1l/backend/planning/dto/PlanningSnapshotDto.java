package com.skr1l.backend.planning.dto;

import java.util.List;

/** Planning input for the requested SKUs; SKUs unknown to the backend are listed separately. */
public record PlanningSnapshotDto(
  List<PlanningProductDto> products,
  List<String> unknownSkus
) {
}
