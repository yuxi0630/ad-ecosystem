package com.adplatform.service;

import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;

final class BusinessRules {

  private BusinessRules() {}

  static void require(boolean condition, String message) {
    if (!condition) throw new ResponseStatusException(
      HttpStatus.CONFLICT,
      message
    );
  }
}
