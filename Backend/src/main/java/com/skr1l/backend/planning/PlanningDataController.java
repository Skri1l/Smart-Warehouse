package com.skr1l.backend.planning;

import com.skr1l.backend.planning.dto.PlanningImportResultDto;
import com.skr1l.backend.planning.dto.PlanningRecommendationBatchDto;
import com.skr1l.backend.planning.dto.PlanningSnapshotDto;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@Tag(name = "Planning data", description = "Data exchange with the Planning service (MANAGER or ADMIN)")
@RestController
@RequiredArgsConstructor
@RequestMapping("/planning")
public class PlanningDataController {

  private final PlanningDataService planningDataService;

  @Operation(summary = "Get stock batches and daily sales history for planning",
    description = "Sales are outgoing stock movements except transfers and write-offs, summed per day "
      + "in [historyFrom, historyTo). Batches are active shelf stock merged by expiration date.")
  @ApiResponse(responseCode = "200", description = "Snapshot returned; unknown SKUs are listed in unknownSkus")
  @ApiResponse(responseCode = "400", description = "Empty SKU list or invalid history period")
  @GetMapping("/snapshot")
  public ResponseEntity<PlanningSnapshotDto> getSnapshot(
    @RequestParam("sku") List<String> skus,
    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate historyFrom,
    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate historyTo) {

    return ResponseEntity.ok(planningDataService.getSnapshot(skus, historyFrom, historyTo));
  }

  @Operation(summary = "Store the recommendations of a planning run",
    description = "Creates or updates open (NEW) recommendations, removes open ones the run no longer needs "
      + "and never changes recommendations a manager has already decided on.")
  @ApiResponse(responseCode = "200", description = "Recommendations stored")
  @ApiResponse(responseCode = "400", description = "Invalid or duplicate recommendations")
  @PostMapping("/recommendations")
  public ResponseEntity<PlanningImportResultDto> importRecommendations(
    @Valid @RequestBody PlanningRecommendationBatchDto batch) {

    return ResponseEntity.ok(planningDataService.importRecommendations(batch));
  }
}
