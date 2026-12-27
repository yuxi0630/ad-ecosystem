package com.ecommerce.dao;

import com.ecommerce.model.ShopUser;
import com.ecommerce.dto.RegistrationContact;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class UserDao {
    public static final String OPERATOR_USERNAME = "ecommerce";
    public record PendingContact(UUID subject, String channel, String recipient, boolean allowed, long version) {}
    public record AdAuthorization(boolean allowed, long version, boolean pending) {}
    private static final RowMapper<PendingContact> CONTACT = (rs, row) ->
        new PendingContact(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getBoolean(4), rs.getLong(5));
    private static final String PENDING_CONTACTS = """
        SELECT ad_subject,registration_channel,registration_recipient,advertising_allowed,advertising_version FROM users
        WHERE login_enabled AND registration_recipient IS NOT NULL AND NOT registration_contact_published
        """;
    public record LoginAccount(ShopUser user, String passwordHash, boolean loginEnabled) {}

    public boolean changePassword(long id, String oldHash, String newHash) {
        return db.update("UPDATE users SET password_hash=? WHERE id=? AND password_hash=? AND login_enabled", newHash, id, oldHash) == 1;
    }

    private final JdbcTemplate db;

    public UserDao(JdbcTemplate db) {
        this.db = db;
    }

    public LoginAccount find(String username) {
        return db.query("""
            SELECT id, username, role, nickname, password_hash, login_enabled FROM users WHERE username = ?
            """, (rs, i) -> new LoginAccount(new ShopUser(rs.getLong("id"), rs.getString("username"),
                    rs.getString("role"), rs.getString("nickname")), rs.getString("password_hash"),
                    rs.getBoolean("login_enabled")), username)
            .stream().findFirst().orElse(null);
    }

    public List<PendingContact> pendingContacts() {
        return db.query(PENDING_CONTACTS + " ORDER BY id LIMIT 20", CONTACT);
    }

    public PendingContact pendingContact(String username) {
        return db.query(PENDING_CONTACTS + " AND username=?", CONTACT, username)
            .stream().findFirst().orElse(null);
    }

    public void markContactPublished(UUID subject, long version) {
        db.update("UPDATE users SET registration_contact_published=true WHERE ad_subject=? AND advertising_version=?", subject, version);
    }

    public AdAuthorization advertisingAuthorization(String username) {
        if (username == null) return new AdAuthorization(false,0,false);
        return db.query("""
            SELECT advertising_allowed,advertising_version,NOT registration_contact_published FROM users
            WHERE username=? AND login_enabled
            """,(rs,row)->new AdAuthorization(rs.getBoolean(1),rs.getLong(2),rs.getBoolean(3)),username)
            .stream().findFirst().orElse(new AdAuthorization(false,0,false));
    }

    public boolean accountAuthorized(UUID subject, long version) {
        if (subject == null || version <= 0) return false;
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM users WHERE ad_subject=? AND advertising_allowed AND login_enabled
                AND advertising_version=? AND registration_contact_published)
            """,Boolean.class,subject,version));
    }

    public UUID advertisingSubject(String username) {
        return db.query("SELECT ad_subject FROM users WHERE username=? AND login_enabled",
            (rs, row) -> rs.getObject(1, UUID.class), username).stream().findFirst().orElse(null);
    }

    public Long insertConsumer(String username, String passwordHash, RegistrationContact contact) {
        return db.query("""
            INSERT INTO users(username,password_hash,nickname,role,registration_channel,registration_recipient)
            VALUES (?,?,?,'CONSUMER',?,?)
            ON CONFLICT(registration_channel,registration_recipient) DO NOTHING RETURNING id
            """, (rs, row) -> rs.getLong(1), username, passwordHash, username, contact.channel(),
            contact.normalizedRecipient()).stream().findFirst().orElse(null);
    }

    public void insertOperator(String passwordHash) {
        db.update("""
            INSERT INTO users(username,password_hash,nickname,role)
            VALUES (?,?,'商城运营者','MERCHANT') ON CONFLICT(username) DO NOTHING
            """, OPERATOR_USERNAME, passwordHash);
    }

    public void ensureMerchant(long userId) {
        db.update("INSERT INTO merchants(user_id) VALUES (?) ON CONFLICT(user_id) DO NOTHING", userId);
    }

    public void updateNickname(long userId, String nickname) {
        db.update("UPDATE users SET nickname = ? WHERE id = ?", nickname, userId);
    }
}

