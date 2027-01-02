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

    public boolean claim(UUID browser,UUID account,UUID site,UUID subject,long version,OffsetDateTime boundary) {
        db.update("""
            INSERT INTO anonymous_history_links(visitor_id,account_profile_id,site_id,account_subject,account_version,linked_at)
            VALUES(?,?,?,?,?,?) ON CONFLICT(visitor_id,account_profile_id) DO UPDATE
            SET linked_at=GREATEST(anonymous_history_links.linked_at,excluded.linked_at),
                site_id=excluded.site_id,account_subject=excluded.account_subject,account_version=excluded.account_version
            WHERE excluded.linked_at>=anonymous_history_links.linked_at
            """,browser,account,site,subject,version,boundary);
        return Boolean.TRUE.equals(db.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM anonymous_history_links WHERE account_profile_id=? AND visitor_id=?)",Boolean.class,account,browser));
    }

    public void reconcileBrowser(UUID previous,UUID next) {
        db.update("""
            UPDATE browse_events b SET platform_visitor_id=r.next_id
            FROM visitor_identity_rotations r WHERE r.previous_id=? AND r.next_id=?
                AND b.platform_visitor_id=r.previous_id AND b.account_profile_id IS NULL
            """,previous,next);
    }

    public UUID claimedProfile(UUID browser,OffsetDateTime time) {
        return db.query("""
            SELECT c.account_profile_id FROM anonymous_history_links c
            JOIN registered_account_contacts a ON a.site_id=c.site_id AND a.account_subject=c.account_subject
            JOIN platform_visitors p ON p.id=c.account_profile_id AND p.authorized
            WHERE c.visitor_id=? AND c.linked_at>=? AND a.advertising_allowed AND a.consent_version=c.account_version
            ORDER BY c.linked_at,c.account_profile_id LIMIT 1
            """,(rs,row)->rs.getObject(1,UUID.class),browser,time).stream().findFirst().orElse(null);
    }

    public void attachAnonymous(UUID browser,UUID account) {
        db.update("""
            INSERT INTO anonymous_event_accounts(site_id,event_id,account_profile_id)
            SELECT b.site_id,b.event_id,c.account_profile_id FROM browse_events b
            JOIN anonymous_history_links c ON c.visitor_id=b.platform_visitor_id
            WHERE c.visitor_id=? AND c.account_profile_id=? AND b.account_profile_id IS NULL AND b.occurred_at<=c.linked_at
            ON CONFLICT DO NOTHING
            """,browser,account);
    }

    public List<BrowseEvent> history(UUID visitor, OffsetDateTime cutoff) {
        if (visitor == null) return List.of();
        return db.query("""
            SELECT site_id,product_id,category,tags,occurred_at,event_type,favorite_active FROM browse_events
            WHERE (platform_visitor_id=? OR account_profile_id=? OR EXISTS(
                SELECT 1 FROM anonymous_event_accounts a WHERE a.site_id=browse_events.site_id
                    AND a.event_id=browse_events.event_id AND a.account_profile_id=?))
                AND occurred_at>=? ORDER BY occurred_at DESC
            """, (rs, row) -> {
                var tags = rs.getArray("tags");
                try {
                    return new BrowseEvent(rs.getObject("site_id", UUID.class), rs.getLong("product_id"),
                        rs.getString("category"), List.of((String[]) tags.getArray()),
                        rs.getObject("occurred_at", OffsetDateTime.class),rs.getString("event_type"),rs.getBoolean("favorite_active"));
                } finally { tags.free(); }
            }, visitor, visitor, visitor, cutoff);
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
        db.update("DELETE FROM anonymous_event_accounts WHERE account_profile_id=?",visitor);
        db.update("DELETE FROM anonymous_history_links WHERE account_profile_id=?",visitor);
        db.update("""
            UPDATE browse_events b SET platform_visitor_id=a.account_profile_id,account_profile_id=a.account_profile_id
            FROM anonymous_event_accounts a WHERE a.site_id=b.site_id AND a.event_id=b.event_id
                AND b.platform_visitor_id=? AND b.account_profile_id IS NULL
            """,visitor);
        db.update("DELETE FROM browse_events WHERE platform_visitor_id=?", visitor);
        db.update("UPDATE browse_events SET account_profile_id=NULL WHERE account_profile_id=?", visitor);
        db.update("DELETE FROM user_interest_profiles WHERE visitor_id=?", visitor);
    }

    public void expire(OffsetDateTime cutoff) {
        db.update("DELETE FROM browse_events WHERE occurred_at<?", cutoff);
        db.update("""
            DELETE FROM user_interest_profiles p WHERE NOT EXISTS (
                SELECT 1 FROM browse_events b WHERE b.platform_visitor_id=p.visitor_id OR b.account_profile_id=p.visitor_id
                    OR EXISTS(SELECT 1 FROM anonymous_event_accounts a WHERE a.account_profile_id=p.visitor_id
                        AND a.site_id=b.site_id AND a.event_id=b.event_id)
            )
            """);
    }
}

