package com.ecommerce.dao;

import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BrowseDao {
    public record Pending(UUID eventId, UUID visitorId, long productId, OffsetDateTime timestamp, UUID accountSubject) {}
    private final JdbcTemplate db;
    public BrowseDao(JdbcTemplate db) { this.db = db; }

    public boolean add(Pending event) {
        return db.update("""
            INSERT INTO browse_records(event_id,visitor_id,product_id,occurred_at,account_subject) VALUES (?,?,?,?,?)
            ON CONFLICT(event_id) DO NOTHING
            """, event.eventId(), event.visitorId(), event.productId(), event.timestamp(), event.accountSubject()) == 1;
    }

    public List<Pending> pending() {
        db.update("DELETE FROM browse_records WHERE occurred_at < now()-interval '30 days'");
        db.update("""
            DELETE FROM browse_records r USING visitors v WHERE v.id=r.visitor_id AND v.consent<>'granted'
            """);
        return db.query("""
            SELECT r.* FROM browse_records r JOIN visitors v ON v.id=r.visitor_id
            WHERE v.consent='granted' AND v.synced AND r.attempts<4 AND r.reported_at IS NULL
            ORDER BY r.occurred_at LIMIT 20
            """, (rs,row) -> new Pending(rs.getObject("event_id", UUID.class), rs.getObject("visitor_id", UUID.class),
                rs.getLong("product_id"), rs.getObject("occurred_at", OffsetDateTime.class),
                rs.getObject("account_subject", UUID.class)));
    }

    public void success(UUID event) { db.update("UPDATE browse_records SET reported_at=now() WHERE event_id=?", event); }
    public void failure(UUID event) { db.update("UPDATE browse_records SET attempts=attempts+1 WHERE event_id=?", event); }
}

