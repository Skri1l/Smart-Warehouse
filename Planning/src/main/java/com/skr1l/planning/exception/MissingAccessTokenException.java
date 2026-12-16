package com.skr1l.planning.exception;

public class MissingAccessTokenException extends RuntimeException {

  public MissingAccessTokenException(String message) {
    super(message);
  }
}
