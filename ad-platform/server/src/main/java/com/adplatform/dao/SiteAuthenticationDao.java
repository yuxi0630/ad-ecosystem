package com.adplatform.dao;

import com.adplatform.model.SignedSite;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SiteAuthenticationDao {
    public record SiteSecret(SignedSite site, String ciphertext) {}
    private final JdbcTemplate db;

    public SiteAuthenticationDao(JdbcTemplate db) { this.db = db; }

    public SiteSecret find(String key) {
        return db.query("""
            SELECT c.site_id,c.secret_ciphertext,m.id,a.role,m.website_url
            FROM site_credentials c JOIN members m ON m.id=c.member_id
            JOIN accounts a ON a.id=m.account_id
            WHERE c.api_key=? AND c.status='ACTIVE' AND m.status='ACTIVE'
                AND m.review_status='APPROVED' AND a.status='ACTIVE' AND a.role IN ('ADVERTISER','PUBLISHER')
            """, (rs, row) -> new SiteSecret(new SignedSite(rs.getLong("id"), rs.getObject("site_id", UUID.class),
                rs.getString("role"), rs.getString("website_url")), rs.getString("secret_ciphertext")), key)
            .stream().findFirst().orElse(null);
    }

    public boolean claim(UUID site, UUID nonce, OffsetDateTime until) {
        db.update("DELETE FROM site_request_nonces WHERE expires_at < now()");
        return db.update("""
            INSERT INTO site_request_nonces(site_id,nonce,expires_at) VALUES (?,?,?) ON CONFLICT DO NOTHING
            """, site, nonce, until) == 1;
    }
}

