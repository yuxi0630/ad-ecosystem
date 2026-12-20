package com.socialmedia.dao;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class MediaAdDao {
    private final JdbcTemplate db;
    public MediaAdDao(JdbcTemplate db) { this.db = db; }

    public boolean enabled(String slot) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM ad_slot_configs WHERE code=? AND enabled)
            """, Boolean.class, slot));
    }

    public void issue(UUID delivery, UUID viewer) {
        db.update("INSERT INTO ad_receipts(delivery_id,viewer) VALUES (?,?) ON CONFLICT DO NOTHING", delivery, viewer);
    }

    public boolean owns(UUID delivery, UUID viewer) {
        if (viewer == null) return false;
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM ad_receipts WHERE delivery_id=? AND viewer=? AND expires_at>now())
            """, Boolean.class, delivery, viewer));
    }

    public void expire() {
        db.update("DELETE FROM ad_receipts WHERE expires_at<=now()");
    }
}

