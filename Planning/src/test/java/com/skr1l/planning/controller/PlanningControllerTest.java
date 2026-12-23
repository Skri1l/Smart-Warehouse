package com.skr1l.planning.controller;

import com.skr1l.planning.dto.PlanningRunDto;
import com.skr1l.planning.excel.ExcelOrderReader;
import com.skr1l.planning.exception.GlobalExceptionHandler;
import com.skr1l.planning.exception.InvalidOrderFileException;
import com.skr1l.planning.service.PlanningService;
import jakarta.servlet.http.Cookie;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyBoolean;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class PlanningControllerTest {

  private final ExcelOrderReader reader = mock(ExcelOrderReader.class);
  private final PlanningService planningService = mock(PlanningService.class);

  private MockMvc mockMvc;

  @BeforeEach
  void setUp() {
    mockMvc = MockMvcBuilders.standaloneSetup(new PlanningController(reader, planningService))
      .setControllerAdvice(new GlobalExceptionHandler())
      .build();
  }

  @Test
  void rejectsRequestWithoutToken() throws Exception {
    mockMvc.perform(multipart("/planning").file(file()))
      .andExpect(status().isUnauthorized());

    verify(planningService, never()).run(any(), anyBoolean(), any());
  }

  @Test
  void usesTheWebSessionCookieWhenThereIsNoAuthorizationHeader() throws Exception {
    when(reader.read(any())).thenReturn(List.of());
    when(planningService.run(any(), eq(false), eq("Bearer cookie-token")))
      .thenReturn(new PlanningRunDto(LocalDate.now(), LocalDate.now(), false, List.of(), List.of(), List.of(), null));

    mockMvc.perform(multipart("/planning").file(file())
        .cookie(new Cookie(PlanningController.SESSION_COOKIE, "cookie-token")))
      .andExpect(status().isOk());

    verify(planningService).run(any(), eq(false), eq("Bearer cookie-token"));
  }

  @Test
  void rejectsNonBearerAuthorization() throws Exception {
    mockMvc.perform(multipart("/planning").file(file()).header("Authorization", "Basic dXNlcjpwdw=="))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void passesTheUserTokenToThePlanning() throws Exception {
    when(reader.read(any())).thenReturn(List.of());
    when(planningService.run(any(), eq(true), eq("Bearer user-token")))
      .thenReturn(new PlanningRunDto(LocalDate.now(), LocalDate.now(), false, List.of(), List.of(), List.of(), null));

    mockMvc.perform(multipart("/planning").file(file()).param("dryRun", "true")
        .header("Authorization", "Bearer user-token"))
      .andExpect(status().isOk());

    verify(planningService).run(any(), eq(true), eq("Bearer user-token"));
  }

  private MockMultipartFile file() {
    return new MockMultipartFile("file", "orders.xlsx",
      "application/vnd.openxmlformats-officedocument.spreadsheetml.sheet", new byte[] {1, 2, 3});
  }

  @Test
  void rejectsBlankSessionCookieAndEmptyBearerToken() throws Exception {
    mockMvc.perform(multipart("/planning").file(file())
        .cookie(new Cookie(PlanningController.SESSION_COOKIE, "")))
      .andExpect(status().isUnauthorized());
    mockMvc.perform(multipart("/planning").file(file()).header("Authorization", "Bearer "))
      .andExpect(status().isUnauthorized());
  }

  @Test
  void rejectsEmptyFile() throws Exception {
    mockMvc.perform(multipart("/planning").file(new MockMultipartFile("file", new byte[0]))
        .header("Authorization", "Bearer user-token"))
      .andExpect(status().isBadRequest())
      .andExpect(jsonPath("$.details[0]").value("The file is empty"));
  }

  @Test
  void rejectsUnreadableFile() throws Exception {
    MultipartFile file = mock(MultipartFile.class);
    when(file.getInputStream()).thenThrow(new IOException("disk error"));
    PlanningController controller = new PlanningController(reader, planningService);

    InvalidOrderFileException exception = assertThrows(InvalidOrderFileException.class,
      () -> controller.plan("Bearer user-token", null, file, false));

    assertEquals(List.of("The file cannot be read"), exception.getErrors());
  }
}
