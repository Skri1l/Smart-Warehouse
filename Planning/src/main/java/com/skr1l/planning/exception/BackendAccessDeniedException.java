package com.skr1l.planning.exception;

import org.springframework.http.HttpStatus;

public class BackendAccessDeniedException extends RuntimeException {

  private final HttpStatus status;

  public BackendAccessDeniedException(HttpStatus status, String message, Throwable cause) {
    super(message, cause);
    this.status = status;
  }

  public HttpStatus getStatus() {
    return status;
  }
}
