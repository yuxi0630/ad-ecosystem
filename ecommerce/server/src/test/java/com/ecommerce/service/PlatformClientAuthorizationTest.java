package com.ecommerce.service;

import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class PlatformClientAuthorizationTest {
    @Test void requestsRequireCredentialsObtainedByAuthorization() {
        var connection = mock(PlatformConnection.class);
        var client = new PlatformClient(null, "http://localhost:8082", connection);
        var failure = assertThrows(ResponseStatusException.class,
            () -> client.call("PUT", "/api/site/products", null));
        assertEquals(503, failure.getStatusCode().value());
        assertTrue(failure.getReason().contains("授权并连接"));
        assertFalse(client.hasActiveAuthorization());
    }
}
