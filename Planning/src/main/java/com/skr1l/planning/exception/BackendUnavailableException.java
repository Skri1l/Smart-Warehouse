package com.skr1l.planning.exception;

/** The Backend could not be reached or refused a request; the run cannot continue. */
public class BackendUnavailableException extends RuntimeException {

  public BackendUnavailableException(String message, Throwable cause) {
    super(message, cause);
  }
}
