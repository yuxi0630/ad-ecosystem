package com.ecommerce.service;

import jakarta.annotation.PostConstruct;
import jakarta.annotation.PreDestroy;
import java.sql.Connection;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.postgresql.PGConnection;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;

/** Database notifications wake the sender; only failed sends schedule a retry. */
@Component
@org.springframework.boot.sql.init.dependency.DependsOnDatabaseInitialization
public class CatalogSyncWorker {
    private static final Logger LOG = LoggerFactory.getLogger(CatalogSyncWorker.class);
    private final DataSource dataSource;
    private final CatalogSyncService catalog;
    private final ScheduledExecutorService sender = Executors.newSingleThreadScheduledExecutor(task -> {
        var thread = new Thread(task, "catalog-sender"); thread.setDaemon(true); return thread;
    });
    private volatile boolean running;
    private volatile Connection listener;
    private ScheduledFuture<?> pending;
    private Thread receiver;

    public CatalogSyncWorker(DataSource dataSource, CatalogSyncService catalog) {
        this.dataSource = dataSource; this.catalog = catalog;
    }

    @PostConstruct public void start() {
        running = true;
        receiver = new Thread(this::listen, "catalog-notifications");
        receiver.setDaemon(true);
        receiver.start();
    }

    private void listen() {
        while (running) {
            try (var connection = dataSource.getConnection()) {
                listener = connection;
                try (var statement = connection.createStatement()) { statement.execute("LISTEN ecommerce_catalog_changed"); }
                // Recover committed changes missed while the server was stopped or disconnected.
                request(0);
                var postgres = connection.unwrap(PGConnection.class);
                while (running) {
                    var notifications = postgres.getNotifications(0);
                    if (notifications != null && notifications.length > 0) request(0);
                }
            } catch (Exception exception) {
                if (!running) return;
                LOG.warn("Catalog notification connection lost; reconnecting: {}", exception.getClass().getSimpleName());
                try { Thread.sleep(3000); } catch (InterruptedException interrupted) { Thread.currentThread().interrupt(); return; }
            } finally { listener = null; }
        }
    }

    synchronized void request(long delaySeconds) {
        if (!running) return;
        if (pending != null && !pending.isDone()) {
            if (delaySeconds > 0) return;
            pending.cancel(false);
        }
        pending = sender.schedule(this::send, delaySeconds, TimeUnit.SECONDS);
    }

    private void send() {
        synchronized (this) { pending = null; }
        try {
            var result = catalog.flush();
            if (result == CatalogSyncService.Result.MORE) request(0);
            else if (result == CatalogSyncService.Result.RETRY) request(30);
        } catch (Exception exception) {
            LOG.warn("Catalog delivery failed; will retry: {}", exception.getClass().getSimpleName());
            request(30);
        }
    }

    @PreDestroy public void stop() {
        running = false;
        sender.shutdownNow();
        if (receiver != null) receiver.interrupt();
        var connection = listener;
        if (connection != null) try { connection.close(); } catch (java.sql.SQLException ignored) {}
    }
}
