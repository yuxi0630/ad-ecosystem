package com.newsmedia.dao;

import com.newsmedia.dto.RegistrationContact;
import java.time.OffsetDateTime;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ReaderDao {
    public record PendingContact(UUID subject, String channel, String recipient) {}
    private static final RowMapper<PendingContact> CONTACT = (rs, row) ->
        new PendingContact(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3));
    private static final String PENDING_CONTACTS = """
        SELECT ad_subject,registration_channel,registration_recipient FROM users
        WHERE login_enabled AND registration_recipient IS NOT NULL AND NOT registration_contact_published
        """;
    public record Reader(long id, String username) {}
    public record Account(Reader reader, String passwordHash, UUID advertisingSubject) {}
    public record Comment(long id, String author, String body, OffsetDateTime createdAt) {}

    private final JdbcTemplate db;
    public ReaderDao(JdbcTemplate db) { this.db = db; }

    public Account account(String username) {
        return db.query("SELECT id,username,password_hash,ad_subject FROM users WHERE username=? AND login_enabled", (rs, row) ->
            new Account(new Reader(rs.getLong("id"), rs.getString("username")), rs.getString("password_hash"),
                rs.getObject("ad_subject", UUID.class)), username).stream().findFirst().orElse(null);
    }

    public List<PendingContact> pendingContacts() {
        return db.query(PENDING_CONTACTS + " ORDER BY id LIMIT 20", CONTACT);
    }

    public PendingContact pendingContact(String username) {
        return db.query(PENDING_CONTACTS + " AND username=?", CONTACT, username)
            .stream().findFirst().orElse(null);
    }

    public void markContactPublished(UUID subject) {
        db.update("UPDATE users SET registration_contact_published=true WHERE ad_subject=?", subject);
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

    public List<Comment> comments(long article) {
        return db.query("""
            SELECT c.id,COALESCE(u.display_name,u.username) AS author,c.body,c.created_at
            FROM article_comments c JOIN users u ON u.id=c.user_id
            JOIN articles a ON a.id=c.article_id WHERE c.article_id=? AND NOT a.archived ORDER BY c.created_at DESC,c.id DESC
            """, (rs, row) -> new Comment(rs.getLong("id"), rs.getString("author"), rs.getString("body"),
                rs.getObject("created_at", OffsetDateTime.class)), article);
    }

    public boolean addComment(long article, long user, String body) {
        return db.update("""
            INSERT INTO article_comments(article_id,user_id,body)
            SELECT id,?,? FROM articles WHERE id=? AND NOT archived
            """, user, body, article) == 1;
    }
}
