package com.adplatform.dao;

import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AccountContactDao {
    private final JdbcTemplate db;
    public AccountContactDao(JdbcTemplate db) { this.db = db; }

    public void register(UUID site, UUID account, String channel, String key, UUID profile) {
        db.update("""
            INSERT INTO registered_account_contacts(site_id,account_subject,channel,contact_key,profile_id)
            VALUES (?,?,?,?,?)
            ON CONFLICT(site_id,account_subject) DO UPDATE SET
              channel=excluded.channel,contact_key=excluded.contact_key,profile_id=excluded.profile_id
            """, site, account, channel, key, profile);
    }

    public UUID linkedProfile(UUID site, UUID account) {
        if (account == null) return null;
        UUID verified = uniqueShopProfile("verified_account_contacts", site, account);
        return verified != null ? verified : uniqueShopProfile("registered_account_contacts", site, account);
    }

    private UUID uniqueShopProfile(String contactTable, UUID site, UUID account) {
        var profiles = db.query("""
            SELECT DISTINCT shop.profile_id FROM %s media
            JOIN %s shop ON shop.channel=media.channel AND shop.contact_key=media.contact_key
            JOIN platform_visitors v ON v.id=shop.profile_id AND v.authorized
            JOIN site_credentials c ON c.site_id=shop.site_id AND c.status='ACTIVE'
            JOIN members m ON m.id=c.member_id AND m.member_type='ADVERTISER' AND m.status='ACTIVE' AND m.review_status='APPROVED'
            JOIN accounts a ON a.id=m.account_id AND a.status='ACTIVE'
            WHERE media.site_id=? AND media.account_subject=? LIMIT 2
            """.formatted(contactTable, contactTable), (rs, row) -> rs.getObject(1, UUID.class), site, account);
        return profiles.size() == 1 ? profiles.getFirst() : null;
    }
}
