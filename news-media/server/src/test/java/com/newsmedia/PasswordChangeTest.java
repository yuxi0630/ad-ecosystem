package com.newsmedia;

import com.adecosystem.account.PasswordChange;
import org.junit.jupiter.api.Test;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class PasswordChangeTest {
    private final BCryptPasswordEncoder encoder = new BCryptPasswordEncoder(4);
    private final String hash = encoder.encode("old123");

    @Test void acceptsSixCharactersAndStoresEncodedPassword() {
        var result = PasswordChange.encode(new PasswordChange.Input("old123", "new123", "new123"), hash, encoder);
        assertNotEquals("new123", result);
        assertTrue(encoder.matches("new123", result));
        assertFalse(encoder.matches("old123", result));
    }

    @Test void rejectsWrongCurrentPassword() {
        assertThrows(ResponseStatusException.class, () -> PasswordChange.encode(
            new PasswordChange.Input("wrong", "new123", "new123"), hash, encoder));
    }

    @Test void rejectsShortAndMismatchedPasswords() {
        assertThrows(ResponseStatusException.class, () -> PasswordChange.encode(
            new PasswordChange.Input("old123", "12345", "12345"), hash, encoder));
        assertThrows(ResponseStatusException.class, () -> PasswordChange.encode(
            new PasswordChange.Input("old123", "new123", "new456"), hash, encoder));
    }

    @Test void rejectsPasswordsBeyondBcryptByteLimit() {
        var password = "密".repeat(25);
        assertThrows(ResponseStatusException.class, () -> PasswordChange.encode(
            new PasswordChange.Input("old123", password, password), hash, encoder));
    }
}
