package com.skr1l.backend.planning;

import com.skr1l.backend.planning.dto.PlanningImportResultDto;
import com.skr1l.backend.planning.dto.PlanningRecommendationBatchDto;
import com.skr1l.backend.planning.dto.PlanningRecommendationDto;
import com.skr1l.backend.planning.dto.PlanningSnapshotDto;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

import java.time.LocalDate;
import java.util.List;

import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@ExtendWith(MockitoExtension.class)
class PlanningDataControllerTest {

  @Mock
  private PlanningDataService planningDataService;

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(new PlanningDataController(planningDataService)).build();
  }

  @Test
  void getSnapshotShouldPassSkusAndPeriod() throws Exception {
    when(planningDataService.getSnapshot(
      List.of("COLA", "FANTA"), LocalDate.of(2026, 11, 9), LocalDate.of(2026, 12, 7)))
      .thenReturn(new PlanningSnapshotDto(List.of(), List.of("FANTA")));

    mockMvc.perform(get("/planning/snapshot").param("sku", "COLA", "FANTA")
        .param("historyFrom", "2026-11-09").param("historyTo", "2026-12-07"))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.unknownSkus[0]").value("FANTA"));
  }

  @Test
  void importRecommendationsShouldReturnResult() throws Exception {
    when(planningDataService.importRecommendations(new PlanningRecommendationBatchDto(List.of("COLA"),
      List.of(new PlanningRecommendationDto(
        "COLA", 30, LocalDate.of(2026, 12, 9), LocalDate.of(2026, 12, 10), "reason")))))
      .thenReturn(new PlanningImportResultDto(1, 0, 0, 0, List.of()));

    mockMvc.perform(post("/planning/recommendations").contentType(MediaType.APPLICATION_JSON).content("""
        {"skus":["COLA"],"recommendations":[{"sku":"COLA","quantity":30,
          "orderDate":"2026-12-09","requiredBy":"2026-12-10","reason":"reason"}]}
        """))
      .andExpect(status().isOk())
      .andExpect(jsonPath("$.created").value(1));
  }

  @Test
  void importRecommendationsShouldRejectEmptySkus() throws Exception {
    mockMvc.perform(post("/planning/recommendations").contentType(MediaType.APPLICATION_JSON)
        .content("{\"skus\":[],\"recommendations\":[]}"))
      .andExpect(status().isBadRequest());

    verifyNoInteractions(planningDataService);
  }
}
