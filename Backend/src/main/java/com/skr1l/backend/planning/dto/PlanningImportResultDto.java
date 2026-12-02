package com.skr1l.backend.planning.dto;

import java.util.List;

/**
 * What the backend did with a planning run.
 *
 * @param created     new recommendations
 * @param updated     open (NEW) recommendations whose quantity, order date or reason changed
 * @param skipped     recommendations already approved, ordered or completed by a manager, left untouched
 * @param removed     open recommendations the run no longer needs
 * @param unknownSkus SKUs that do not exist in the backend
 */
public record PlanningImportResultDto(
  int created,
  int updated,
  int skipped,
  int removed,
  List<String> unknownSkus
) {
}
