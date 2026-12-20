package com.socialmedia.dao;

import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class VisitorDao {
    public record Choice(String consent, boolean synced, boolean pendingRevoke) {}
    private final JdbcTemplate db;
    public VisitorDao(JdbcTemplate db) { this.db = db; }

    public Choice get(UUID id) {
        if (id == null) return new Choice("unset", false, false);
        return db.query("""
            SELECT consent,synced,pending_revoke FROM visitors WHERE id=?
            """, (rs,row) -> new Choice(rs.getString(1), rs.getBoolean(2), rs.getBoolean(3)), id)
            .stream().findFirst().orElse(new Choice("unset", false, false));
    }

    public void choose(UUID id, String value) {
        db.update("""
            INSERT INTO visitors(id,consent) VALUES (?,?) ON CONFLICT(id) DO UPDATE SET consent=excluded.consent,
              pending_revoke=visitors.pending_revoke OR (excluded.consent='denied' AND
                  (visitors.synced OR visitors.sync_state IS NOT NULL)),
              synced=visitors.synced AND excluded.consent='granted',
              sync_state=NULL,return_path=NULL,state_expiry=NULL
            """, id, value);
    }

    public boolean start(UUID id, UUID state, String path) {
        return db.update("""
            UPDATE visitors SET sync_state=?,return_path=?,state_expiry=now()+interval '2 minutes'
            WHERE id=? AND consent='granted' AND NOT pending_revoke
            """, state, path, id) == 1;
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

