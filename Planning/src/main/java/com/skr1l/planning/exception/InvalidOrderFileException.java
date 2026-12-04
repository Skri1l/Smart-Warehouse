package com.skr1l.planning.exception;

import java.util.List;

/** The uploaded order file cannot be used; {@link #getErrors()} lists every problem found. */
public class InvalidOrderFileException extends RuntimeException {

  private final List<String> errors;

  public InvalidOrderFileException(List<String> errors) {
    super("Order file is invalid: " + String.join("; ", errors));
    this.errors = List.copyOf(errors);
  }

  public List<String> getErrors() {
    return errors;
  }
}
