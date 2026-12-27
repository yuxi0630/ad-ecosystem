package com.adecosystem.media.dao;

import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;

public class AdEventDao {
    public record Pending(UUID eventId, UUID deliveryId, String kind, OffsetDateTime timestamp) {}
    private final JdbcTemplate db;
    public AdEventDao(JdbcTemplate db) { this.db = db; }

    public boolean enqueue(UUID viewer, String kind, UUID event, UUID delivery, OffsetDateTime time) {
        return db.update("""
            INSERT INTO ad_event_outbox(event_id,delivery_id,viewer,kind,occurred_at) VALUES (?,?,?,?,?)
            ON CONFLICT(event_id) DO UPDATE SET event_id=excluded.event_id
            WHERE ad_event_outbox.delivery_id=excluded.delivery_id AND ad_event_outbox.viewer=excluded.viewer
                AND ad_event_outbox.kind=excluded.kind AND ad_event_outbox.occurred_at=excluded.occurred_at
            """, event, delivery, viewer, kind, time) == 1;
    }

    public List<UUID> pending() {
        return db.query("""
            SELECT event_id FROM ad_event_outbox WHERE status='PENDING' AND next_attempt<=now()
                ORDER BY next_attempt,event_id LIMIT 20
            """, (rs,row) -> rs.getObject(1, UUID.class));
    }

    public Pending claim(UUID event) {
        return db.query("""
            UPDATE ad_event_outbox SET next_attempt=now()+interval '30 seconds',attempts=attempts+1
            WHERE event_id=? AND status='PENDING' AND next_attempt<=now()
            RETURNING event_id,delivery_id,kind,occurred_at
            """, (rs,row) -> new Pending(rs.getObject(1, UUID.class), rs.getObject(2, UUID.class),
                rs.getString(3), rs.getObject(4, OffsetDateTime.class)), event).stream().findFirst().orElse(null);
    }

    public void complete(UUID event, boolean accepted) {
        db.update("UPDATE ad_event_outbox SET status=? WHERE event_id=?", accepted ? "SENT" : "REJECTED", event);
    }

    public void retry(UUID event) {
        db.update("""
            UPDATE ad_event_outbox SET next_attempt=now()+make_interval(secs=>LEAST(300, power(2,LEAST(attempts,8)))::int)
            WHERE event_id=? AND status='PENDING'
            """, event);
    }

    public void expire() {
        db.update("UPDATE ad_event_outbox SET status='REJECTED' WHERE status='PENDING' AND created_at<now()-interval '1 day'");
        db.update("DELETE FROM ad_event_outbox WHERE status<>'PENDING' AND created_at<now()-interval '2 days'");
    }
}
