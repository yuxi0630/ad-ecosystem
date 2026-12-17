package com.adplatform.exception;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

public final class BusinessRules {

  private BusinessRules() {}

  public static void require(boolean condition, String message) {
    if (!condition) throw new ResponseStatusException(
      HttpStatus.CONFLICT,
      message
    );
  }
}
