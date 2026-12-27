package com.adplatform.service;

import java.util.concurrent.*;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.support.*;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class CredentialPushServiceTest {
    @Test void acknowledgedDeliveryRemovesJobAndRecordsConnection() throws Exception {
        delivery(204, true);
    }

    @Test void failedDeliveryStaysPendingForRetry() throws Exception {
        delivery(503, false);
    }

    private void delivery(int status, boolean success) throws Exception {
        var db = mock(JdbcTemplate.class);
        var issuer = mock(CredentialIssuer.class);
        var registration = mock(PublisherRegistrationService.class);
        var row = mock(java.sql.ResultSet.class);
        var request = java.util.UUID.randomUUID();
        when(row.getObject(1, java.util.UUID.class)).thenReturn(request);
        when(row.getString(2)).thenReturn("http://localhost:3001");
        when(row.getString(3)).thenReturn("encrypted-token");
        when(row.getString(4)).thenReturn("current-key");
        when(row.getString(5)).thenReturn("encrypted-secret");
        when(row.getTimestamp(6)).thenReturn(java.sql.Timestamp.from(java.time.Instant.now()));
        when(issuer.decrypt("encrypted-token")).thenReturn("authorized-token".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        when(issuer.decrypt("encrypted-secret")).thenReturn("site-secret".getBytes(java.nio.charset.StandardCharsets.UTF_8));
        when(registration.siteApi("http://localhost:3001")).thenReturn(java.net.URI.create("http://localhost:8081"));
        doAnswer(call -> java.util.List.of(call.<org.springframework.jdbc.core.RowMapper<?>>getArgument(1).mapRow(row, 0)))
            .when(db).query(anyString(), org.mockito.ArgumentMatchers.<org.springframework.jdbc.core.RowMapper<Object>>any(), any());
        var service = new CredentialPushService(db, issuer, registration, new tools.jackson.databind.ObjectMapper()) {
            @Override protected int send(java.net.http.HttpRequest call) {
                assertEquals("http://localhost:8081/api/publisher-authorization/credentials", call.uri().toString());
                return status;
            }
        };
        try {
            service.deliver(9);
            if (success) verify(db).update(startsWith("DELETE FROM credential_push_jobs"), eq(9L), eq("current-key"));
            else {
                verify(db, never()).update(startsWith("DELETE FROM credential_push_jobs"), any(), any());
                verify(db).update(startsWith("UPDATE credential_push_jobs SET attempts"), eq(9L));
            }
        } finally { service.stop(); }
    }
    @Test void onlyPushesAfterSuccessfulCommit() throws Exception {
        var db = mock(JdbcTemplate.class);
        var deliveries = new LinkedBlockingQueue<Long>();
        when(db.update(anyString(), any(Object[].class))).thenReturn(1);
        var service = new CredentialPushService(db, null, null, null) {
            @Override void deliver(long member) { deliveries.add(member); }
        };
        try {
            TransactionSynchronizationManager.initSynchronization();
            service.enqueue(9);
            assertNull(deliveries.poll());
            var callbacks = TransactionSynchronizationManager.getSynchronizations();
            assertEquals(1, callbacks.size());
            callbacks.forEach(TransactionSynchronization::afterCommit);
            assertEquals(9L, deliveries.poll(3, TimeUnit.SECONDS));
        } finally { TransactionSynchronizationManager.clearSynchronization(); service.stop(); }
    }

    @Test void rolledBackIssuanceDoesNotSendCredentials() {
        var db = mock(JdbcTemplate.class);
        var deliveries = new LinkedBlockingQueue<Long>();
        when(db.update(anyString(), any(Object[].class))).thenReturn(1);
        var service = new CredentialPushService(db, null, null, null) {
            @Override void deliver(long member) { deliveries.add(member); }
        };
        try {
            TransactionSynchronizationManager.initSynchronization();
            service.enqueue(9);
            TransactionSynchronizationManager.getSynchronizations().forEach(callback -> callback.afterCompletion(TransactionSynchronization.STATUS_ROLLED_BACK));
            assertNull(deliveries.poll());
        } finally { TransactionSynchronizationManager.clearSynchronization(); service.stop(); }
    }
}
