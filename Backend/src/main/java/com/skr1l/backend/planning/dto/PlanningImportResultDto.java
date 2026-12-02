package com.skr1l.backend.planning.dto;

import java.util.List;

public record PlanningImportResultDto(
  int created,
  int updated,
  int skipped,
  int removed,
  List<String> unknownSkus
) {
}
