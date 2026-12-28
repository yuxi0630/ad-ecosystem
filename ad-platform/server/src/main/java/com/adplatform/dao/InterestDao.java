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
            INSERT INTO browse_events(site_id,event_id,platform_visitor_id,account_profile_id,product_id,category,tags,occurred_at,event_type)
            VALUES (?,?,?,?,?,?,?,?,?) ON CONFLICT DO NOTHING
            """, browse.siteId(), event, visitor, account, browse.productId(), browse.category(),
                 browse.tags().toArray(String[]::new), browse.time(), browse.eventType()) == 1;
    }

    public List<BrowseEvent> history(UUID visitor, OffsetDateTime cutoff) {
        if (visitor == null) return List.of();
        return db.query("""
            SELECT site_id,product_id,category,tags,occurred_at,event_type,favorite_active FROM browse_events
            WHERE (platform_visitor_id=? OR account_profile_id=?) AND occurred_at>=? ORDER BY occurred_at DESC
            """, (rs, row) -> {
                var tags = rs.getArray("tags");
                try {
                    return new BrowseEvent(rs.getObject("site_id", UUID.class), rs.getLong("product_id"),
                        rs.getString("category"), List.of((String[]) tags.getArray()),
                        rs.getObject("occurred_at", OffsetDateTime.class),rs.getString("event_type"),rs.getBoolean("favorite_active"));
                } finally { tags.free(); }
            }, visitor, visitor, cutoff);
    }

    public boolean favoriteState(UUID site,UUID account,long product,long version,boolean active) {
        return db.update("""
            INSERT INTO favorite_interest_states(site_id,account_profile_id,product_id,state_version,active) VALUES(?,?,?,?,?)
            ON CONFLICT(site_id,account_profile_id,product_id) DO UPDATE
            SET state_version=excluded.state_version,active=excluded.active
            WHERE favorite_interest_states.state_version<excluded.state_version
            """,site,account,product,version,active)==1;
    }

    public boolean hasFavoriteState(UUID site,UUID account,long product) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM favorite_interest_states WHERE site_id=? AND account_profile_id=? AND product_id=?)",Boolean.class,site,account,product));
    }

    public void favorite(UUID event,UUID profile,BrowseEvent favorite) {
        db.update("""
            INSERT INTO browse_events(site_id,event_id,platform_visitor_id,account_profile_id,product_id,category,tags,occurred_at,event_type,favorite_active)
            VALUES(?,?,?,?,?,?,?,?,'FAVORITE',true)
            ON CONFLICT(site_id,account_profile_id,product_id) WHERE event_type='FAVORITE'
            DO UPDATE SET favorite_active=true,occurred_at=excluded.occurred_at,category=excluded.category,tags=excluded.tags
            """,favorite.siteId(),event,profile,profile,favorite.productId(),favorite.category(),favorite.tags().toArray(String[]::new),favorite.time());
    }

    public void cancelFavorite(UUID site,UUID account,long product) {
        db.update("UPDATE browse_events SET favorite_active=false WHERE site_id=? AND account_profile_id=? AND product_id=? AND event_type='FAVORITE'",site,account,product);
    }

    public List<UUID> detachAccountBrowsing() {
        return db.query("""
            WITH legacy AS MATERIALIZED (
                SELECT site_id,event_id,platform_visitor_id,account_profile_id FROM browse_events
                WHERE account_profile_id IS NOT NULL AND platform_visitor_id<>account_profile_id
                FOR UPDATE
            ), changed AS (
                UPDATE browse_events b SET platform_visitor_id=l.account_profile_id
                FROM legacy l WHERE b.site_id=l.site_id AND b.event_id=l.event_id
                RETURNING l.platform_visitor_id AS browser,l.account_profile_id AS account
            )
            SELECT browser AS id FROM changed UNION SELECT account AS id FROM changed
            """, (rs,row) -> rs.getObject("id",UUID.class));
    }

    public void deleteProfile(UUID visitor) {
        db.update("DELETE FROM user_interest_profiles WHERE visitor_id=?", visitor);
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

