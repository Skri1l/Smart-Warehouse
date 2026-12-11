package com.skr1l.planning.exception;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.ExceptionHandler;
import org.springframework.web.bind.annotation.RestControllerAdvice;
import org.springframework.web.multipart.MaxUploadSizeExceededException;
import org.springframework.web.multipart.support.MissingServletRequestPartException;

import java.util.List;

@RestControllerAdvice
public class GlobalExceptionHandler {

  private static final Logger log = LoggerFactory.getLogger(GlobalExceptionHandler.class);

  @ExceptionHandler(InvalidOrderFileException.class)
  public ResponseEntity<ErrorResponse> handleInvalidFile(InvalidOrderFileException exception) {
    return error(HttpStatus.BAD_REQUEST, "The order file is invalid", exception.getErrors());
  }

  @ExceptionHandler(MissingServletRequestPartException.class)
  public ResponseEntity<ErrorResponse> handleMissingFile(MissingServletRequestPartException exception) {
    return error(HttpStatus.BAD_REQUEST, "Attach the order file as the 'file' part", List.of());
  }

  @ExceptionHandler(MaxUploadSizeExceededException.class)
  public ResponseEntity<ErrorResponse> handleTooLarge(MaxUploadSizeExceededException exception) {
    return error(HttpStatus.CONTENT_TOO_LARGE, "The order file is too large", List.of());
  }

  @ExceptionHandler(BackendUnavailableException.class)
  public ResponseEntity<ErrorResponse> handleBackend(BackendUnavailableException exception) {
    log.warn(exception.getMessage(), exception);
    return error(HttpStatus.BAD_GATEWAY, exception.getMessage(), List.of());
  }

  @ExceptionHandler(BackendAccessDeniedException.class)
  public ResponseEntity<ErrorResponse> handleAccessDenied(BackendAccessDeniedException exception) {
    return error(exception.getStatus(), exception.getMessage(), List.of());
  }

  @ExceptionHandler(MissingAccessTokenException.class)
  public ResponseEntity<ErrorResponse> handleMissingToken(MissingAccessTokenException exception) {
    return error(HttpStatus.UNAUTHORIZED, exception.getMessage(), List.of());
  }

  private static ResponseEntity<ErrorResponse> error(HttpStatus status, String message, List<String> details) {
    return ResponseEntity.status(status).body(new ErrorResponse(status.value(), message, details));
  }
}
