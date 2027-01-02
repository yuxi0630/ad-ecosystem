package com.newsmedia.dao;

import com.newsmedia.dto.RegistrationContact;
import com.newsmedia.model.Reader;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ReaderDao {
    public record PendingContact(UUID subject, String channel, String recipient, boolean allowed, long version) {}
    public record AdAuthorization(boolean allowed, long version, boolean pending) {}
    private static final RowMapper<PendingContact> CONTACT = (rs, row) ->
        new PendingContact(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getBoolean(4), rs.getLong(5));
    private static final String PENDING_CONTACTS = """
        SELECT ad_subject,registration_channel,registration_recipient,advertising_allowed,advertising_version FROM users
        WHERE login_enabled AND registration_recipient IS NOT NULL AND NOT registration_contact_published
        """;
    public record Account(Reader reader, String passwordHash, UUID advertisingSubject) {}
    public record Comment(long id, String author, String body, OffsetDateTime createdAt, long ownerId, boolean hidden) {}
    public record Profile(long id, String username, String nickname, String contactChannel, String contact) {}
    public record OwnComment(long id, long articleId, String title, String body, OffsetDateTime createdAt, boolean hidden) {}

    public boolean changePassword(long id, String oldHash, String newHash) {
        return db.update("UPDATE users SET password_hash=? WHERE id=? AND password_hash=? AND login_enabled", newHash, id, oldHash) == 1;
    }

    private final JdbcTemplate db;
    public ReaderDao(JdbcTemplate db) { this.db = db; }

    public Profile profile(String username) {
        return db.query("SELECT id,username,COALESCE(display_name,username),registration_channel,registration_recipient FROM users WHERE username=? AND login_enabled",
            (rs, row) -> new Profile(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4), rs.getString(5)), username)
            .stream().findFirst().orElse(null);
    }

    public void nickname(String username, String nickname) {
        db.update("UPDATE users SET display_name=? WHERE username=? AND login_enabled", nickname, username);
    }

    public List<OwnComment> ownComments(String username) {
        return db.query("""
            SELECT c.id,c.article_id,a.title,c.body,c.created_at,(c.admin_hidden OR a.admin_hidden) AS hidden FROM article_comments c
            JOIN users u ON u.id=c.user_id JOIN articles a ON a.id=c.article_id
            WHERE u.username=? AND u.login_enabled AND NOT a.archived AND NOT a.is_test_data AND NOT u.is_test_account ORDER BY c.created_at DESC,c.id DESC LIMIT 50
            """, (rs, row) -> new OwnComment(rs.getLong(1), rs.getLong(2), rs.getString(3), rs.getString(4),
                rs.getObject(5, OffsetDateTime.class),rs.getBoolean("hidden")), username);
    }

    public Account account(String username) {
        return db.query("SELECT id,username,password_hash,ad_subject FROM users WHERE username=? AND login_enabled", (rs, row) ->
            new Account(new Reader(rs.getLong("id"), rs.getString("username")), rs.getString("password_hash"),
                rs.getObject("ad_subject", UUID.class)), username).stream().findFirst().orElse(null);
    }

    public boolean loginDisabled(String username) {
        return Boolean.TRUE.equals(db.queryForObject(
            "SELECT EXISTS(SELECT 1 FROM users WHERE username=? AND NOT login_enabled)", Boolean.class, username));
    }

    public List<PendingContact> pendingContactsForTarget(String target) {
        return db.query(PENDING_CONTACTS.replace("AND NOT registration_contact_published", "AND (NOT registration_contact_published OR registration_contact_target IS DISTINCT FROM ?)") + " ORDER BY id LIMIT 20", CONTACT,target);
    }

    public PendingContact pendingContactForTarget(String username,String target) {
        return db.query(PENDING_CONTACTS.replace("AND NOT registration_contact_published", "AND (NOT registration_contact_published OR registration_contact_target IS DISTINCT FROM ?)") + " AND username=?",CONTACT,target,username).stream().findFirst().orElse(null);
    }

    public void markContactPublishedToTarget(UUID subject,long version,String target) {
        db.update("UPDATE users SET registration_contact_published=true,registration_contact_target=? WHERE ad_subject=? AND advertising_version=?",target,subject,version);
    }

    public AdAuthorization advertisingAuthorizationForTarget(String username,String target) {
        if(username==null) return new AdAuthorization(false,0,false);
        return db.query("SELECT advertising_allowed,advertising_version,(NOT registration_contact_published OR registration_contact_target IS DISTINCT FROM ?) FROM users WHERE username=? AND login_enabled",
            (rs,row)->new AdAuthorization(rs.getBoolean(1),rs.getLong(2),rs.getBoolean(3)),target,username).stream().findFirst().orElse(new AdAuthorization(false,0,false));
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
        var account = account(username);
        return account == null ? null : account.advertisingSubject();
    }

    public boolean register(String username, String passwordHash, RegistrationContact contact) {
        return db.update("""
            INSERT INTO users(username,password_hash,registration_channel,registration_recipient) VALUES (?,?,?,?)
            ON CONFLICT(registration_channel,registration_recipient) DO NOTHING
            """, username, passwordHash, contact.channel(), contact.normalizedRecipient()) == 1;
    }

    public List<Comment> commentsForViewer(long article, long viewer) {
        return db.query("""
            SELECT c.id,COALESCE(u.display_name,u.username) AS author,c.body,c.created_at,c.user_id,c.admin_hidden AS hidden
            FROM article_comments c JOIN users u ON u.id=c.user_id
            JOIN articles a ON a.id=c.article_id WHERE c.article_id=? AND NOT a.archived AND NOT a.admin_hidden AND NOT a.is_test_data
            AND (NOT c.admin_hidden OR c.user_id=?) AND NOT u.is_test_account ORDER BY c.created_at DESC,c.id DESC
            """, (rs, row) -> new Comment(rs.getLong("id"), rs.getString("author"), rs.getString("body"),
                rs.getObject("created_at", OffsetDateTime.class), rs.getLong("user_id"), rs.getBoolean("hidden")), article, viewer);
    }

    public boolean deleteComment(long id, long owner) {
        return db.update("DELETE FROM article_comments WHERE id=? AND user_id=?", id, owner) == 1;
    }

    public boolean addComment(long article, long user, String body) {
        return db.update("""
            INSERT INTO article_comments(article_id,user_id,body)
            SELECT id,?,? FROM articles WHERE id=? AND NOT archived AND NOT admin_hidden AND NOT is_test_data
            """, user, body, article) == 1;
    }
}
