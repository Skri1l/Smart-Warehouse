package com.skr1l.planning.controller;

import com.skr1l.planning.dto.PlanningRunDto;
import com.skr1l.planning.excel.ExcelOrderReader;
import com.skr1l.planning.exception.InvalidOrderFileException;
import com.skr1l.planning.exception.MissingAccessTokenException;
import com.skr1l.planning.service.PlanningService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.Parameter;
import io.swagger.v3.oas.annotations.responses.ApiResponse;
import io.swagger.v3.oas.annotations.tags.Tag;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestHeader;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestPart;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.multipart.MultipartFile;

import java.io.IOException;
import java.io.InputStream;
import java.util.List;

@Tag(name = "Planning", description = "Demand forecast and replenishment planning")
@RestController
@RequestMapping("/planning")
public class PlanningController {

  private static final String BEARER_PREFIX = "Bearer ";
  /** HttpOnly session cookie of the web UI, set by the Backend on sign-in (ADR-0012). */
  static final String SESSION_COOKIE = "SW_SESSION";

  private final ExcelOrderReader reader;
  private final PlanningService planningService;

  public PlanningController(ExcelOrderReader reader, PlanningService planningService) {
    this.reader = reader;
    this.planningService = planningService;
  }

  @Operation(summary = "Plan purchases from an order file",
    description = "Columns: order number, SKU, product name, quantity, date of need. Days without orders "
      + "are filled with forecast sales (average of the same weekday over the last weeks). "
      + "Recommendations are stored in the Backend unless dryRun is true.")
  @ApiResponse(responseCode = "200", description = "Plan calculated")
  @ApiResponse(responseCode = "400", description = "The order file is invalid; every problem is listed")
  @ApiResponse(responseCode = "401", description = "No access token, or the token is invalid or expired")
  @ApiResponse(responseCode = "403", description = "The user is not a MANAGER or ADMIN of a company")
  @ApiResponse(responseCode = "502", description = "The Backend is unavailable or refused the request")
  @PostMapping(consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
  public ResponseEntity<PlanningRunDto> plan(
    @Parameter(hidden = true)
    @RequestHeader(value = HttpHeaders.AUTHORIZATION, required = false) String authorization,
    @Parameter(hidden = true)
    @CookieValue(value = SESSION_COOKIE, required = false) String sessionToken,
    @RequestPart("file") MultipartFile file,
    @Parameter(description = "Calculate only, do not store recommendations")
    @RequestParam(defaultValue = "false") boolean dryRun) {

    // The web UI has no token of its own: it calls through the same origin with its session cookie.
    if (authorization == null && sessionToken != null && !sessionToken.isBlank()) {
      authorization = BEARER_PREFIX + sessionToken;
    }
    if (authorization == null || !authorization.regionMatches(true, 0, BEARER_PREFIX, 0, BEARER_PREFIX.length())
      || authorization.length() <= BEARER_PREFIX.length()) {
      throw new MissingAccessTokenException("Send the user's access token as 'Authorization: Bearer <token>'");
    }

    if (file.isEmpty()) {
      throw new InvalidOrderFileException(List.of("The file is empty"));
    }

    try (InputStream input = file.getInputStream()) {
      return ResponseEntity.ok(planningService.run(reader.read(input), dryRun, authorization));
    } catch (IOException exception) {
      throw new InvalidOrderFileException(List.of("The file cannot be read"));
    }
  }
}
