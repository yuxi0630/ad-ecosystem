package com.adplatform.dao;

import com.adplatform.model.BrowseEvent;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class InterestDao {
    private final JdbcTemplate db;
    public InterestDao(JdbcTemplate db) { this.db = db; }

    public boolean insert(UUID event, UUID visitor, UUID account, BrowseEvent browse) {
        return db.update("""
            INSERT INTO browse_events(site_id,event_id,platform_visitor_id,account_profile_id,product_id,category,tags,occurred_at)
            VALUES (?,?,?,?,?,?,?,?) ON CONFLICT DO NOTHING
            """, browse.siteId(), event, visitor, account, browse.productId(), browse.category(),
                 browse.tags().toArray(String[]::new), browse.time()) == 1;
    }

    public List<BrowseEvent> history(UUID visitor, OffsetDateTime cutoff) {
        if (visitor == null) return List.of();
        return db.query("""
            SELECT site_id,product_id,category,tags,occurred_at FROM browse_events
            WHERE (platform_visitor_id=? OR account_profile_id=?) AND occurred_at>=? ORDER BY occurred_at DESC
            """, (rs, row) -> {
                var tags = rs.getArray("tags");
                try {
                    return new BrowseEvent(rs.getObject("site_id", UUID.class), rs.getLong("product_id"),
                        rs.getString("category"), List.of((String[]) tags.getArray()),
                        rs.getObject("occurred_at", OffsetDateTime.class));
                } finally { tags.free(); }
            }, visitor, visitor, cutoff);
    }

    public void save(UUID visitor, String categories, String tags) {
        db.update("""
            INSERT INTO user_interest_profiles(visitor_id,categories,tags) VALUES (?,?::jsonb,?::jsonb)
            ON CONFLICT(visitor_id) DO UPDATE SET categories=excluded.categories,tags=excluded.tags,updated_at=now()
            """, visitor, categories, tags);
    }

    public List<Map<String, Object>> profiles() {
        return db.queryForList("""
            SELECT p.visitor_id AS id, p.categories::text AS categories, p.tags::text AS tags, p.updated_at AS time
            FROM user_interest_profiles p JOIN platform_visitors v ON v.id=p.visitor_id
            WHERE v.authorized ORDER BY p.updated_at DESC
            """);
    }

    public List<UUID> sites(UUID visitor) {
        return db.query("SELECT site_id FROM cookie_identity_mapping WHERE platform_visitor_id=? ORDER BY site_id",
            (rs, row) -> rs.getObject(1, UUID.class), visitor);
    }

    public void clear(UUID visitor) {
        db.update("DELETE FROM browse_events WHERE platform_visitor_id=?", visitor);
        db.update("UPDATE browse_events SET account_profile_id=NULL WHERE account_profile_id=?", visitor);
        db.update("DELETE FROM user_interest_profiles WHERE visitor_id=?", visitor);
    }

    public void expire(OffsetDateTime cutoff) {
        db.update("DELETE FROM browse_events WHERE occurred_at<?", cutoff);
        db.update("""
            DELETE FROM user_interest_profiles p WHERE NOT EXISTS (
                SELECT 1 FROM browse_events b WHERE b.platform_visitor_id=p.visitor_id OR b.account_profile_id=p.visitor_id
            )
            """);
    }
}

