package com.ecommerce.service;

import com.adecosystem.connection.*;
import java.sql.ResultSet;
import java.time.Instant;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.*;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CredentialReceptionTest {
    @Test void onlyAuthorizedCurrentDeliveriesAreSaved() throws Exception {
        var db = mock(JdbcTemplate.class);
        var connection = mock(SiteConnection.class);
        var service = new MediaRegistrationAuthorization(db, null, connection, null);
        var now = Instant.now();
        var request = UUID.randomUUID();
        var row = mock(ResultSet.class);
        when(row.getString(1)).thenReturn("authorized-token");
        when(row.getTimestamp(2)).thenReturn(java.sql.Timestamp.from(now));
        doAnswer(call -> List.of(call.<RowMapper<?>>getArgument(1).mapRow(row, 0)))
            .when(db).query(anyString(), org.mockito.ArgumentMatchers.<RowMapper<Object>>any(), any());
        var wrongToken = new MediaRegistrationController.CredentialDelivery(request, "wrong-token", "key", "secret", now);
        assertEquals(403, assertThrows(ResponseStatusException.class, () -> service.receive(wrongToken)).getStatusCode().value());
        var old = new MediaRegistrationController.CredentialDelivery(request, "authorized-token", "key", "secret", now.minusSeconds(1));
        assertEquals(409, assertThrows(ResponseStatusException.class, () -> service.receive(old)).getStatusCode().value());
        verifyNoInteractions(connection);
        var valid = new MediaRegistrationController.CredentialDelivery(request, "authorized-token", "key", "secret", now);
        service.receive(valid);
        service.receive(valid);
        verify(connection, times(2)).acceptCredential("key", "secret");
    }
}
