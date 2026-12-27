package com.ecommerce.service;

import java.sql.Connection;
import java.sql.Statement;
import java.util.concurrent.*;
import javax.sql.DataSource;
import org.junit.jupiter.api.Test;
import org.postgresql.PGConnection;
import org.postgresql.PGNotification;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class CatalogSyncWorkerTest {
    @Test void committedNotificationsWakeSenderWithoutPeriodicCatalogPolling() throws Exception {
        var source = mock(DataSource.class);
        var connection = mock(Connection.class);
        var postgres = mock(PGConnection.class);
        var catalog = mock(CatalogSyncService.class);
        var notifications = new LinkedBlockingQueue<PGNotification[]>();
        var initial = new CountDownLatch(1);
        var changed = new CountDownLatch(1);
        when(source.getConnection()).thenReturn(connection);
        when(connection.createStatement()).thenReturn(mock(Statement.class));
        when(connection.unwrap(PGConnection.class)).thenReturn(postgres);
        when(postgres.getNotifications(0)).thenAnswer(call -> notifications.take());
        when(catalog.flush()).thenAnswer(call -> { initial.countDown(); return CatalogSyncService.Result.DONE; });
        var worker = new CatalogSyncWorker(source, catalog);
        try {
            worker.start();
            assertTrue(initial.await(3, TimeUnit.SECONDS));
            verify(catalog, after(150).times(1)).flush();
            when(catalog.flush()).thenAnswer(call -> { changed.countDown(); return CatalogSyncService.Result.DONE; });
            notifications.add(new PGNotification[]{mock(PGNotification.class)});
            assertTrue(changed.await(3, TimeUnit.SECONDS));
            verify(catalog, timeout(1000).times(2)).flush();
        } finally { worker.stop(); }
    }
}
