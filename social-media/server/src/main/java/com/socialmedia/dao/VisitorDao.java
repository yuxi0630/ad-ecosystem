package com.socialmedia.dao;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class VisitorDao {
    public record Choice(String consent, boolean synced, boolean pendingRevoke, boolean syncPending) {
        public boolean needsSync() {
            return !"denied".equals(consent) && !synced && !pendingRevoke && !syncPending;
        }
    }
    private final JdbcTemplate db;
    public VisitorDao(JdbcTemplate db) { this.db = db; }

    public Choice get(UUID id) {
        if (id == null) return new Choice("unset", false, false, false);
        return db.query("""
            SELECT consent,synced,pending_revoke,state_expiry>now() FROM visitors WHERE id=?
            """, (rs,row) -> new Choice(rs.getString(1), rs.getBoolean(2), rs.getBoolean(3), rs.getBoolean(4)), id)
            .stream().findFirst().orElse(new Choice("unset", false, false, false));
    }

    public boolean start(UUID id, UUID state, String path) {
        return db.update("""
            INSERT INTO visitors(id,consent,sync_state,return_path,state_expiry)
            VALUES (?,'granted',?,?,now()+interval '2 minutes')
            ON CONFLICT(id) DO UPDATE SET sync_state=excluded.sync_state,
                return_path=excluded.return_path,state_expiry=excluded.state_expiry
            WHERE visitors.consent='granted' AND NOT visitors.synced AND NOT visitors.pending_revoke
                AND (visitors.state_expiry IS NULL OR visitors.state_expiry<=now())
            """, id, state, path) == 1;
    }

    public String callback(UUID id, UUID state) {
        return db.query("""
            SELECT return_path FROM visitors WHERE id=? AND sync_state=? AND state_expiry>now()
            AND consent='granted' AND NOT pending_revoke
            """, (rs,row) -> rs.getString(1), id, state).stream().findFirst().orElse(null);
    }

    public void finish(UUID id, UUID state) {
        db.update("""
            UPDATE visitors SET sync_state=NULL,return_path=NULL,state_expiry=NULL,synced=true
            WHERE id=? AND sync_state=? AND consent='granted' AND NOT pending_revoke
            """, id, state);
    }

    public List<UUID> revocations() {
        return db.query("SELECT id FROM visitors WHERE pending_revoke LIMIT 20", (rs,row) -> rs.getObject(1, UUID.class));
    }

    public void revoked(UUID id) {
        db.update("UPDATE visitors SET pending_revoke=false WHERE id=?", id);
    }
}

