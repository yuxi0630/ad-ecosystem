package com.ecommerce.dao;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class VisitorDao {
    public record Choice(String consent, boolean synced, boolean pendingRevoke, boolean syncPending,
                         long version, long reportedVersion, UUID account) {
        public boolean allowed() { return version > 0 && "granted".equals(consent) && !pendingRevoke && version == reportedVersion; }
        public boolean needsSync() { return allowed() && !synced && !syncPending; }
        public boolean pending() { return version > reportedVersion; }
    }
    public record Update(UUID visitor, String choice, long version, UUID account) {}
    private final JdbcTemplate db;
    public VisitorDao(JdbcTemplate db) { this.db = db; }

    public boolean freshIdentity(UUID id) {
        return Boolean.TRUE.equals(db.queryForObject("SELECT fresh_identity FROM visitors WHERE id=?",Boolean.class,id));
    }
    public void ensureVisitor(UUID id) {
        db.update("INSERT INTO visitors(id,consent) VALUES (?,'denied') ON CONFLICT DO NOTHING",id);
    }

    public Choice get(UUID id) {
        if (id == null) return empty();
        return db.query("""
            SELECT CASE WHEN consent_version=0 THEN 'unset' ELSE consent END,
                synced,pending_revoke,state_expiry>now(),consent_version,reported_version,consent_account
            FROM visitors WHERE id=?
            """, (rs,row) -> new Choice(rs.getString(1), rs.getBoolean(2), rs.getBoolean(3), rs.getBoolean(4),
                rs.getLong(5), rs.getLong(6), rs.getObject(7, UUID.class)), id).stream().findFirst().orElse(empty());
    }

    private Choice empty() { return new Choice("unset", false, false, false, 0, 0, null); }

    public boolean choose(UUID id, String choice, UUID account) {
        return db.update("""
            INSERT INTO visitors(id,consent,consent_version,consent_account,pending_revoke)
            VALUES (?,?,1,?,?='denied')
            ON CONFLICT(id) DO UPDATE SET consent=excluded.consent,consent_version=visitors.consent_version+1,
                consent_account=excluded.consent_account,pending_revoke=excluded.pending_revoke,
                synced=false,sync_state=NULL,return_path=NULL,state_expiry=NULL
            WHERE NOT visitors.pending_revoke
            """, id, choice, account, choice) == 1;
    }

    public List<Update> pending() {
        return db.query("""
            SELECT id,consent,consent_version,consent_account FROM visitors
            WHERE consent_version>reported_version ORDER BY pending_revoke DESC,id LIMIT 20
            """, (rs,row) -> new Update(rs.getObject(1, UUID.class), rs.getString(2), rs.getLong(3), rs.getObject(4, UUID.class)));
    }

    public void reported(UUID id, long version) {
        db.update("""
            UPDATE visitors SET reported_version=?,pending_revoke=false WHERE id=? AND consent_version=?
            """, version, id, version);
    }

    public boolean start(UUID id, UUID state, String path) {
        return db.update("""
            UPDATE visitors SET sync_state=?,return_path=?,state_expiry=now()+interval '2 minutes'
            WHERE id=? AND consent='granted' AND consent_version>0 AND consent_version=reported_version
                AND NOT synced AND NOT pending_revoke AND (state_expiry IS NULL OR state_expiry<=now())
            """, state, path, id) == 1;
    }

    public String callback(UUID id, UUID state) {
        return db.query("""
            SELECT return_path FROM visitors WHERE id=? AND sync_state=? AND state_expiry>now()
                AND consent='granted' AND NOT pending_revoke AND consent_version=reported_version
            """, (rs,row) -> rs.getString(1), id, state).stream().findFirst().orElse(null);
    }

    public void finish(UUID id, UUID state) {
        db.update("""
            UPDATE visitors SET sync_state=NULL,return_path=NULL,state_expiry=NULL,synced=true,fresh_identity=false
            WHERE id=? AND sync_state=? AND consent='granted' AND NOT pending_revoke
            """, id, state);
    }

    public void invalidateSync(UUID id) {
        db.update("UPDATE visitors SET synced=false,sync_state=NULL,state_expiry=NULL WHERE id=?", id);
    }
}
