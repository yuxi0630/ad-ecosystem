package com.adplatform.dao;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class IdentityDao {
    public record SyncTicket(UUID ticket, UUID site, UUID localVisitor, UUID state, String callback,boolean freshIdentity) {
        public SyncTicket(UUID ticket,UUID site,UUID localVisitor,UUID state,String callback) {this(ticket,site,localVisitor,state,callback,false);}
    }
    public record Redirect(UUID state, String callback) {}
    private final JdbcTemplate db;
    public IdentityDao(JdbcTemplate db) { this.db = db; }

    public boolean lockConsented(UUID site, UUID visitor) {
        if (visitor == null) return false;
        return db.query("SELECT allowed FROM site_visitor_consents WHERE site_id=? AND local_visitor_id=? FOR UPDATE",
            (rs,row) -> rs.getBoolean(1), site, visitor).stream().findFirst().orElse(false);
    }

    public boolean lockConsented(UUID site, UUID visitor, long version) {
        if (visitor == null || version <= 0) return false;
        return db.query("SELECT allowed AND version=? FROM site_visitor_consents WHERE site_id=? AND local_visitor_id=? FOR UPDATE",
            (rs,row) -> rs.getBoolean(1), version, site, visitor).stream().findFirst().orElse(false);
    }

    public boolean lockAccountConsented(UUID site, UUID account, long version) {
        if (account == null || version <= 0) return false;
        return db.query("""
            SELECT advertising_allowed AND consent_version=? FROM registered_account_contacts
            WHERE site_id=? AND account_subject=? FOR UPDATE
            """,(rs,row)->rs.getBoolean(1),version,site,account).stream().findFirst().orElse(false);
    }

    public boolean consent(UUID site, UUID visitor, boolean allowed, long version) {
        return db.update("""
            INSERT INTO site_visitor_consents(site_id,local_visitor_id,allowed,version) VALUES (?,?,?,?)
            ON CONFLICT(site_id,local_visitor_id) DO UPDATE SET allowed=excluded.allowed,version=excluded.version
            WHERE site_visitor_consents.version<excluded.version
            """, site, visitor, allowed, version) == 1;
    }

    public void denyConsent(UUID site, UUID visitor) {
        db.update("UPDATE site_visitor_consents SET allowed=false WHERE site_id=? AND local_visitor_id=?", site, visitor);
    }

    public void clearAccount(UUID profile) {
        // Remove this account's association, preserving independently consented guest events.
        db.update("DELETE FROM anonymous_event_accounts WHERE account_profile_id=?",profile);
        db.update("DELETE FROM anonymous_history_links WHERE account_profile_id=?",profile);
        db.update("DELETE FROM user_interest_profiles WHERE visitor_id=?",profile);
        db.update("DELETE FROM browse_events WHERE platform_visitor_id=? OR account_profile_id=?", profile, profile);
    }

    public void start(SyncTicket ticket) {
        db.update("DELETE FROM cookie_sync_tickets WHERE expires_at < now()");
        db.update("""
            INSERT INTO cookie_sync_tickets(ticket,site_id,local_visitor_id,state,callback,fresh_identity)
            VALUES (?,?,?,?,?,?)
            """, ticket.ticket(), ticket.site(), ticket.localVisitor(), ticket.state(), ticket.callback(),ticket.freshIdentity());
    }

    public boolean freshTicket(UUID ticket) {
        return db.query("SELECT fresh_identity FROM cookie_sync_tickets WHERE ticket=? AND expires_at>now()",
            (rs,row)->rs.getBoolean(1),ticket).stream().findFirst().orElse(false);
    }

    public boolean hasVisitor(UUID id) {
        return id != null && Boolean.TRUE.equals(db.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM platform_visitors WHERE id=? AND authorized)", Boolean.class, id));
    }

    public void createVisitor(UUID id) {
        db.update("INSERT INTO platform_visitors(id) VALUES (?)", id);
    }

    public void ensureProfile(UUID id) {
        db.update("INSERT INTO platform_visitors(id) VALUES (?) ON CONFLICT (id) DO NOTHING", id);
    }

    public Redirect bindBrowser(UUID ticket, UUID visitor, UUID code) {
        return db.query("""
            UPDATE cookie_sync_tickets t SET platform_visitor_id=?,code=?
            WHERE ticket=? AND code IS NULL AND expires_at > now()
            AND EXISTS (SELECT 1 FROM site_credentials c JOIN members m ON m.id=c.member_id
                        JOIN accounts a ON a.id=m.account_id WHERE c.site_id=t.site_id AND c.status='ACTIVE'
                        AND m.status='ACTIVE' AND m.review_status='APPROVED' AND a.status='ACTIVE')
            RETURNING state,callback
            """, (rs, row) -> new Redirect(rs.getObject("state", UUID.class), rs.getString("callback")),
            visitor, code, ticket).stream().findFirst().orElse(null);
    }

    public UUID consume(UUID site, UUID code, UUID state, UUID localVisitor) {
        return db.query("""
            DELETE FROM cookie_sync_tickets WHERE site_id=? AND code=? AND state=? AND local_visitor_id=?
                AND expires_at > now() RETURNING platform_visitor_id
            """, (rs, row) -> rs.getObject(1, UUID.class), site, code, state, localVisitor)
            .stream().findFirst().orElse(null);
    }

    public void associate(UUID site, UUID localVisitor, UUID visitor) {
        db.update("""
            INSERT INTO cookie_identity_mapping(site_id,local_visitor_id,platform_visitor_id) VALUES (?,?,?)
            ON CONFLICT(site_id,local_visitor_id) DO UPDATE SET platform_visitor_id=excluded.platform_visitor_id,
                updated_at=now()
            """, site, localVisitor, visitor);
    }

    public UUID resolve(UUID site, UUID visitor) {
        return resolveAt(site,visitor,java.time.OffsetDateTime.now());
    }

    public UUID resolveAt(UUID site,UUID visitor,java.time.OffsetDateTime time) {
        if (visitor == null) return null;
        return db.query("""
            WITH RECURSIVE lineage(id,depth) AS (
                SELECT platform_visitor_id,0 FROM cookie_identity_mapping WHERE site_id=? AND local_visitor_id=?
                UNION ALL SELECT r.next_id,l.depth+1 FROM lineage l JOIN visitor_identity_rotations r ON r.previous_id=l.id
                    WHERE l.depth<64
            ) SELECT p.id FROM lineage l JOIN platform_visitors p ON p.id=l.id AND p.authorized
            ORDER BY l.depth DESC LIMIT 1
            """, (rs, row) -> rs.getObject(1, UUID.class), site, visitor).stream().findFirst().orElse(null);
    }

    public UUID canonical(UUID id) {
        if(id==null) return null;
        return db.query("""
            WITH RECURSIVE lineage(id,depth) AS (
                SELECT ?::uuid,0 UNION ALL SELECT r.next_id,l.depth+1 FROM lineage l
                JOIN visitor_identity_rotations r ON r.previous_id=l.id WHERE l.depth<64
            ) SELECT p.id FROM lineage l JOIN platform_visitors p ON p.id=l.id AND p.authorized ORDER BY depth DESC LIMIT 1
            """,(rs,row)->rs.getObject(1,UUID.class),id).stream().findFirst().orElse(null);
    }

    public UUID ticketVisitor(UUID ticket) {
        return db.query("""
            SELECT m.platform_visitor_id FROM cookie_sync_tickets t JOIN cookie_identity_mapping m
                ON m.site_id=t.site_id AND m.local_visitor_id=t.local_visitor_id
            WHERE t.ticket=? AND t.expires_at>now() AND t.code IS NULL
            """,(rs,row)->rs.getObject(1,UUID.class),ticket).stream().findFirst().orElse(null);
    }

    public boolean rotate(UUID previous,UUID next) {
        if(previous==null || next==null || previous.equals(next)) return false;
        return db.update("""
            INSERT INTO visitor_identity_rotations(previous_id,next_id,rotated_at)
            SELECT old.id,new.id,new.created_at FROM platform_visitors old CROSS JOIN platform_visitors new
            WHERE old.id=? AND new.id=? AND old.authorized AND new.authorized AND old.created_at<new.created_at
                AND NOT EXISTS(SELECT 1 FROM registered_account_contacts a WHERE a.profile_id IN(old.id,new.id))
            ON CONFLICT DO NOTHING
            """,previous,next)==1;
    }

    public boolean lockAuthorized(UUID id) {
        return db.query("SELECT authorized FROM platform_visitors WHERE id=? FOR UPDATE",
            (rs, row) -> rs.getBoolean(1), id).stream().findFirst().orElse(false);
    }

    public void revoke(UUID site, UUID localVisitor) {
        db.update("DELETE FROM cookie_sync_tickets WHERE site_id=? AND local_visitor_id=?", site, localVisitor);
        UUID id = resolve(site, localVisitor);
        if (id == null) return;
        // Preserve already-associated history under its separately authorized account.
        db.update("""
            UPDATE browse_events b SET platform_visitor_id=a.account_profile_id,account_profile_id=a.account_profile_id
            FROM anonymous_event_accounts a WHERE a.site_id=b.site_id AND a.event_id=b.event_id
                AND b.platform_visitor_id=? AND b.account_profile_id IS NULL
            """,id);
        db.update("UPDATE platform_visitors SET authorized=false WHERE id=?", id);
        db.update("""
            DELETE FROM user_interest_profiles WHERE visitor_id=? OR visitor_id IN
                (SELECT account_profile_id FROM browse_events WHERE platform_visitor_id=?)
            """, id, id);
        // Cookie refusal removes browser linkage without erasing separately authorized account history.
        db.update("""
            UPDATE browse_events SET platform_visitor_id=account_profile_id
            WHERE platform_visitor_id=? AND account_profile_id IS NOT NULL
            """, id);
        db.update("DELETE FROM browse_events WHERE platform_visitor_id=?", id);
        db.update("DELETE FROM user_interest_profiles WHERE visitor_id=?", id);
        db.update("DELETE FROM cookie_identity_mapping WHERE platform_visitor_id=?", id);
    }
}

