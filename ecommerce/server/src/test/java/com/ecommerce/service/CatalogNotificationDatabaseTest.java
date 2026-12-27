package com.ecommerce.service;

import java.nio.file.*;
import java.sql.*;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.postgresql.PGConnection;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_CATALOG_DB_TEST", matches="true")
class CatalogNotificationDatabaseTest {
    @Test void commitNotifiesRollbackAndSyncBookkeepingDoNot() throws Exception {
        String schema = "catalog_test_" + UUID.randomUUID().toString().replace("-", "");
        String channel = schema;
        var url = System.getenv("CATALOG_TEST_DB_URL");
        var user = System.getenv("CATALOG_TEST_DB_USER");
        var password = System.getenv("CATALOG_TEST_DB_PASSWORD");
        try (var writer = DriverManager.getConnection(url, user, password);
             var listener = DriverManager.getConnection(url, user, password);
             var statement = writer.createStatement(); var listen = listener.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            try {
                statement.execute("SET search_path TO " + schema);
                statement.execute("""
                    CREATE TABLE products(id bigint PRIMARY KEY,name text,price numeric,category text,description text,
                      image_url text,status text,merchant_id bigint,updated_at timestamptz DEFAULT now(),synced_version timestamptz);
                    CREATE TABLE product_tags(product_id bigint,tag text);
                    """);
                var sql = Files.readString(Path.of("src/main/resources/schema.sql"));
                int start = sql.indexOf("CREATE OR REPLACE FUNCTION notify_catalog_product_change()");
                String end = "FOR EACH ROW EXECUTE FUNCTION notify_catalog_tag_change();";
                int finish = sql.indexOf(end, start) + end.length();
                statement.execute(sql.substring(start, finish).replace("ecommerce_catalog_changed", channel));
                listen.execute("LISTEN " + channel);
                var notifications = listener.unwrap(PGConnection.class);
                writer.setAutoCommit(false);
                statement.execute("INSERT INTO products(id,name,status) VALUES(1,'original','ON_SHELF')");
                assertEquals(0, notifications.getNotifications(100).length);
                writer.commit();
                assertTrue(notifications.getNotifications(1000).length > 0);
                statement.execute("UPDATE products SET synced_version=updated_at WHERE id=1");
                writer.commit();
                assertEquals(0, notifications.getNotifications(100).length);
                statement.execute("UPDATE products SET name='rolled back' WHERE id=1");
                writer.rollback();
                assertEquals(0, notifications.getNotifications(100).length);
                Timestamp before;
                try (var rows = statement.executeQuery("SELECT updated_at FROM products WHERE id=1")) { rows.next(); before = rows.getTimestamp(1); }
                statement.execute("INSERT INTO product_tags VALUES(1,'new tag')");
                writer.commit();
                assertTrue(notifications.getNotifications(1000).length > 0);
                try (var rows = statement.executeQuery("SELECT updated_at FROM products WHERE id=1")) {
                    rows.next(); assertTrue(rows.getTimestamp(1).after(before));
                }
                statement.execute("UPDATE products SET status='DELETED' WHERE id=1");
                writer.commit();
                assertTrue(notifications.getNotifications(1000).length > 0);
            } finally {
                writer.rollback();
                writer.setAutoCommit(true);
                statement.execute("DROP SCHEMA " + schema + " CASCADE");
            }
        }
    }
}
