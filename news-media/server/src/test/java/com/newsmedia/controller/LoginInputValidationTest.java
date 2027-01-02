package com.newsmedia.controller;

import jakarta.validation.Validation;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class LoginInputValidationTest {
    @Test void loginAcceptsAnyNonblankLengthAndFormat() {
        try (var factory = Validation.buildDefaultValidatorFactory()) {
            var validator = factory.getValidator();
            for (String username : new String[]{"a", "用户名", "x".repeat(100)}) {
                for (String password : new String[]{"1", "p".repeat(100)}) {
                    assertTrue(validator.validate(new ReaderController.Credentials(username, password)).isEmpty());
                }
            }
            assertFalse(validator.validate(new ReaderController.Credentials("", "")).isEmpty());
        }
    }
}