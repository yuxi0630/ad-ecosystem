package com.adplatform.service;

import jakarta.annotation.PreDestroy;
import java.net.URI;
import java.net.http.*;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.util.*;
import java.util.concurrent.*;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.context.event.ApplicationReadyEvent;
import org.springframework.context.event.EventListener;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.*;
import tools.jackson.databind.ObjectMapper;

@Service
@org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
public class CredentialPushService {
    private static final Logger LOG = LoggerFactory.getLogger(CredentialPushService.class);
    private final JdbcTemplate db;
    private final CredentialIssuer issuer;
    private final PublisherRegistrationService registration;
    private final ObjectMapper mapper;
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final ScheduledExecutorService sender = Executors.newSingleThreadScheduledExecutor(task -> {
        var thread = new Thread(task, "credential-push"); thread.setDaemon(true); return thread;
    });

    public CredentialPushService(JdbcTemplate db, CredentialIssuer issuer, PublisherRegistrationService registration, ObjectMapper mapper) {
        this.db = db; this.issuer = issuer; this.registration = registration; this.mapper = mapper;
    }

    @EventListener public void issued(CredentialIssuer.Issued event) { enqueue(event.memberId()); }

    public void enqueue(long member) {
        int queued = db.update("""
            INSERT INTO credential_push_jobs(member_id,api_key)
            SELECT c.member_id,c.api_key FROM site_credentials c
            JOIN publisher_registration_consents r ON r.member_id=c.member_id
            WHERE c.member_id=? AND r.token_ciphertext IS NOT NULL AND c.status='ACTIVE'
            ON CONFLICT(member_id) DO UPDATE SET api_key=excluded.api_key,attempts=0,next_attempt_at=now()
            """, member);
        if (queued == 0) return;
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(new TransactionSynchronization() {
                @Override public void afterCommit() { schedule(member, 0); }
            });
        } else schedule(member, 0);
    }

    @EventListener(ApplicationReadyEvent.class) public void recover() {
        db.queryForList("SELECT member_id FROM credential_push_jobs", Long.class).forEach(member -> schedule(member, 0));
    }

    private void schedule(long member, long delay) { if (!sender.isShutdown()) sender.schedule(() -> deliver(member), delay, TimeUnit.SECONDS); }

    void deliver(long member) {
        String key = null;
        try {
            var rows = db.query("""
                SELECT r.request_id,r.origin,r.token_ciphertext,c.api_key,c.secret_ciphertext,c.updated_at
                FROM credential_push_jobs j JOIN site_credentials c ON c.member_id=j.member_id AND c.api_key=j.api_key
                JOIN publisher_registration_consents r ON r.member_id=c.member_id JOIN members m ON m.id=c.member_id
                JOIN accounts a ON a.id=m.account_id WHERE j.member_id=? AND c.status='ACTIVE'
                AND m.review_status='APPROVED' AND m.status='ACTIVE' AND a.status='ACTIVE'
                """, (rs, row) -> new Delivery(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3),
                    rs.getString(4), rs.getString(5), rs.getTimestamp(6).toInstant().toString()), member);
            if (rows.isEmpty()) return;
            var delivery = rows.getFirst();
            key = delivery.key();
            var body = Map.of("request", delivery.request(), "token", plaintext(delivery.token()),
                "apiKey", key, "apiSecret", plaintext(delivery.secret()), "version", delivery.version());
            URI endpoint = registration.siteApi(delivery.origin()).resolve("/api/publisher-authorization/credentials");
            if (!"https".equalsIgnoreCase(endpoint.getScheme())
                    && !("http".equalsIgnoreCase(endpoint.getScheme()) && Set.of("localhost", "127.0.0.1", "[::1]").contains(endpoint.getHost()))) {
                throw new IllegalStateException("Credential push requires HTTPS or loopback");
            }
            var request = HttpRequest.newBuilder(endpoint).timeout(Duration.ofSeconds(5))
                .header("Content-Type", "application/json")
                .POST(HttpRequest.BodyPublishers.ofByteArray(mapper.writeValueAsBytes(body))).build();
            if (send(request) != 204) throw new IllegalStateException("Credential delivery was not acknowledged");
            db.update("""
                INSERT INTO publisher_connections(member_id,api_key)
                SELECT member_id,api_key FROM site_credentials WHERE member_id=? AND api_key=? AND status='ACTIVE'
                ON CONFLICT(member_id) DO UPDATE SET api_key=excluded.api_key,connected_at=now()
                """, member, key);
            db.update("DELETE FROM credential_push_jobs WHERE member_id=? AND api_key=?", member, key);
        } catch (Exception exception) {
            if (exception instanceof InterruptedException) { Thread.currentThread().interrupt(); return; }
            LOG.warn("Credential push deferred member={} cause={}", member, exception.getClass().getSimpleName());
            db.update("UPDATE credential_push_jobs SET attempts=attempts+1,next_attempt_at=now()+interval '30 seconds' WHERE member_id=?", member);
            schedule(member, 30);
        }
    }

    protected int send(HttpRequest request) throws java.io.IOException, InterruptedException {
        return http.send(request, HttpResponse.BodyHandlers.discarding()).statusCode();
    }

    private String plaintext(String value) throws java.security.GeneralSecurityException {
        return new String(issuer.decrypt(value), StandardCharsets.UTF_8);
    }
    private record Delivery(UUID request, String origin, String token, String key, String secret, String version) {}
    @PreDestroy public void stop() { sender.shutdownNow(); }
}
