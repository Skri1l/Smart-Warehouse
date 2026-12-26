package com.skr1l.planning.exception;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertEquals;

class GlobalExceptionHandlerTest {

  private final GlobalExceptionHandler handler = new GlobalExceptionHandler();

  @Test
  void invalidFileListsEveryProblem() {
    assertError(HttpStatus.BAD_REQUEST, "The order file is invalid", List.of("Row 2: SKU is empty"),
      handler.handleInvalidFile(new InvalidOrderFileException(List.of("Row 2: SKU is empty"))));
  }

  @Test
  void missingFileIsBadRequest() {
    assertError(HttpStatus.BAD_REQUEST, "Attach the order file as the 'file' part", List.of(),
      handler.handleMissingFile(new MissingServletRequestPartException("file")));
  }

  @Test
  void tooLargeFileIsReported() {
    assertError(HttpStatus.CONTENT_TOO_LARGE, "The order file is too large", List.of(),
      handler.handleTooLarge(new MaxUploadSizeExceededException(5)));
  }

  @Test
  void unavailableBackendIsBadGateway() {
    assertError(HttpStatus.BAD_GATEWAY, "backend is unavailable", List.of(),
      handler.handleBackend(new BackendUnavailableException("backend is unavailable", null)));
  }

  @Test
  void deniedAccessKeepsBackendStatus() {
    assertError(HttpStatus.FORBIDDEN, "no role", List.of(),
      handler.handleAccessDenied(new BackendAccessDeniedException(HttpStatus.FORBIDDEN, "no role", null)));
  }

  @Test
  void missingTokenIsUnauthorized() {
    assertError(HttpStatus.UNAUTHORIZED, "no token", List.of(),
      handler.handleMissingToken(new MissingAccessTokenException("no token")));
  }

  private static void assertError(HttpStatus status, String message, List<String> details,
                                  ResponseEntity<ErrorResponse> response) {
    assertEquals(status, response.getStatusCode());
    assertEquals(new ErrorResponse(status.value(), message, details), response.getBody());
  }
}
