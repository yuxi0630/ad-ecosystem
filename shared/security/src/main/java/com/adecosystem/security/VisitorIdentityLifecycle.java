package com.adecosystem.security;

import jakarta.servlet.http.*;
import java.time.*;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.core.Authentication;
import org.springframework.security.web.authentication.logout.LogoutHandler;
import org.springframework.http.ResponseCookie;

/** Persist login boundaries locally; report them independently of login availability. */
public final class VisitorIdentityLifecycle implements LogoutHandler {
    public interface Reporter { void report(Map<String,Object> link); }
    private final JdbcTemplate db;
    private final String application, cookie;
    private final boolean secure;
    private final Reporter reporter;
    public VisitorIdentityLifecycle(JdbcTemplate db,String application,boolean secure,Reporter reporter) {
        this.db=db;this.application=application;this.secure=secure;this.reporter=reporter;
        this.cookie=application.toUpperCase(Locale.ROOT).replace('-','_')+"_VISITOR";
    }
    private UUID visitor(HttpServletRequest request) {
        if(request.getCookies()!=null) for(var c:request.getCookies()) if(c.getName().equals(cookie)) {
            try {return UUID.fromString(c.getValue());} catch(IllegalArgumentException ignored) {return null;}
        }
        return null;
    }
    public void login(HttpServletRequest request,HttpServletResponse response,String username) {
        if(application.equals("ad-platform")) return; // Operator accounts are not consumer interest identities.
        UUID id=visitor(request);
        if(id==null) return;
        db.update("""
            INSERT INTO visitor_account_links(visitor_id,account_subject,account_version,linked_at)
            SELECT v.id,u.ad_subject,u.advertising_version,now() FROM visitors v CROSS JOIN users u
            WHERE v.id=? AND u.username=? AND u.login_enabled AND u.advertising_allowed
                AND v.consent='granted' AND NOT v.pending_revoke AND v.consent_version>0
            ON CONFLICT(visitor_id,account_subject) DO UPDATE
            SET linked_at=excluded.linked_at,published_at=NULL,account_version=excluded.account_version
            """,id,username);
    }
    @Override public void logout(HttpServletRequest request,HttpServletResponse response,Authentication authentication) {
        // A login session ends here; the independently consented browser profile persists.
        response.addHeader("Set-Cookie",ResponseCookie.from(cookie+"_SESSION",UUID.randomUUID().toString()).httpOnly(true).secure(secure)
            .sameSite("Lax").path("/api")
            .maxAge(Duration.ofDays(30)).build().toString());
    }
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay=5000)
    public void flush() {
        if(reporter==null || application.equals("ad-platform")) return;
        var pending=db.queryForList("""
            SELECT l.* FROM visitor_account_links l JOIN users u ON u.ad_subject=l.account_subject
            JOIN visitors v ON v.id=l.visitor_id
            WHERE l.published_at IS NULL AND u.advertising_allowed AND u.login_enabled
                AND u.advertising_version=l.account_version AND u.registration_contact_published
                AND v.consent='granted' AND NOT v.pending_revoke AND v.synced
                AND v.reported_version=v.consent_version ORDER BY l.linked_at LIMIT 20
            """);
        for(var row:pending) {
            try {
                reporter.report(Map.of("visitorId",row.get("visitor_id"),"accountSubject",row.get("account_subject"),
                    "accountConsentVersion",row.get("account_version"),"linkedAt",row.get("linked_at") instanceof OffsetDateTime time
                        ? time.toString() : ((java.sql.Timestamp)row.get("linked_at")).toInstant().toString()));
                db.update("UPDATE visitor_account_links SET published_at=now() WHERE visitor_id=? AND account_subject=? AND linked_at=? AND account_version=?",
                    row.get("visitor_id"),row.get("account_subject"),row.get("linked_at"),row.get("account_version"));
            } catch(org.springframework.web.server.ResponseStatusException error) {
                // Credentials, consent publication, or Cookie Sync may still be pending.
                if(error.getStatusCode().value()!=409) break;
            }
        }
    }
    public void migrate() {
        if(!application.equals("ecommerce")) return;
        db.update("""
            INSERT INTO visitor_account_links(visitor_id,account_subject,account_version,linked_at)
            SELECT r.visitor_id,u.ad_subject,u.advertising_version,min(r.occurred_at)
            FROM browse_records r JOIN users u ON u.ad_subject=r.account_subject
            WHERE u.advertising_allowed AND u.login_enabled
                AND NOT EXISTS(SELECT 1 FROM browse_records x WHERE x.visitor_id=r.visitor_id
                    AND x.account_subject IS NOT NULL AND x.account_subject<>r.account_subject)
            GROUP BY r.visitor_id,u.ad_subject,u.advertising_version ON CONFLICT DO NOTHING
            """);
    }
}
