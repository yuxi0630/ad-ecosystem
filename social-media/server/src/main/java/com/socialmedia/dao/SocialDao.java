package com.socialmedia.dao;

import com.socialmedia.dto.RegistrationContact;
import com.socialmedia.model.SocialModels.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class SocialDao {
    public record PendingContact(UUID subject, String channel, String recipient, boolean allowed, long version) {}
    public record AdAuthorization(boolean allowed, long version, boolean pending) {}
    private static final RowMapper<PendingContact> CONTACT = (rs, row) ->
        new PendingContact(rs.getObject(1, UUID.class), rs.getString(2), rs.getString(3), rs.getBoolean(4), rs.getLong(5));
    private static final String PENDING_CONTACTS = """
        SELECT ad_subject,registration_channel,registration_recipient,advertising_allowed,advertising_version FROM users
        WHERE login_enabled AND registration_recipient IS NOT NULL AND NOT registration_contact_published
        """;
    private static final String SELECT_POST = """
        SELECT p.id,p.owner_id,p.title,p.category,COALESCE(u.nickname,p.seed_author) AS author,
            to_char(p.published_at AT TIME ZONE 'Asia/Shanghai','YYYY-MM-DD HH24:MI') AS published_at,
            CASE WHEN p.image IS NULL THEN p.seed_cover ELSE '/api/articles/' || p.id || '/image' END AS cover,
            p.summary,p.body,p.source_url,p.tags,p.admin_hidden AS hidden,
            p.seed_likes + (SELECT count(*) FROM post_reactions r WHERE r.post_id=p.id AND r.kind='liked') AS like_count,
            p.seed_saves + (SELECT count(*) FROM post_reactions r WHERE r.post_id=p.id AND r.kind='saved') AS save_count,
            COALESCE(u.bio,(SELECT s.bio FROM users s WHERE s.nickname=p.seed_author
                AND NOT s.login_enabled ORDER BY s.id LIMIT 1),'') AS author_bio
        FROM posts p LEFT JOIN users u ON u.id=p.owner_id WHERE NOT p.archived AND NOT p.admin_hidden AND NOT p.is_test_data
        """;
    private static final RowMapper<Post> POST = (rs,row) -> {
        var tags = rs.getArray("tags");
        try {
            return new Post(rs.getLong("id"),rs.getObject("owner_id", Long.class),rs.getString("title"),
                rs.getString("category"),rs.getString("author"),rs.getString("published_at"),rs.getString("cover"),
                rs.getString("summary"),rs.getString("body"),rs.getString("source_url"),
                List.of((String[]) tags.getArray()),rs.getLong("like_count"),rs.getLong("save_count"),
                rs.getString("author_bio"),rs.getBoolean("hidden"));
        } finally {
            tags.free();
        }
    };
    public boolean changePassword(long id, String oldHash, String newHash) {
        return db.update("UPDATE users SET password_hash=? WHERE id=? AND password_hash=? AND login_enabled", newHash, id, oldHash) == 1;
    }

    private final JdbcTemplate db;
    public SocialDao(JdbcTemplate db) { this.db = db; }

    public Account account(String name) {
        return db.query("SELECT * FROM users WHERE username=? AND login_enabled", (rs,row) -> new Account(
            new User(rs.getLong("id"),rs.getString("username"),rs.getString("nickname"),rs.getString("bio"),"MEMBER"),
            rs.getString("password_hash")), name).stream().findFirst().orElse(null);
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
        return db.query("SELECT ad_subject FROM users WHERE username=? AND login_enabled",
            (rs, row) -> rs.getObject(1, UUID.class), username).stream().findFirst().orElse(null);
    }

    public boolean register(String user, String hash, String nickname, RegistrationContact contact) {
        return db.update("""
            INSERT INTO users(username,password_hash,nickname,registration_channel,registration_recipient) VALUES (?,?,?,?,?)
            ON CONFLICT(registration_channel,registration_recipient) DO NOTHING
            """, user, hash, nickname, contact.channel(), contact.normalizedRecipient()) == 1;
    }

    public void profile(long user, String nickname, String bio) {
        db.update("UPDATE users SET nickname=?,bio=? WHERE id=?",nickname,bio,user);
    }

    public List<String> categories() {
        return db.queryForList("SELECT name FROM content_categories ORDER BY position", String.class);
    }

    public List<Post> posts() { return db.query(SELECT_POST + " ORDER BY p.published_at DESC,p.id DESC",POST); }
    public Post post(long id) { return db.query(SELECT_POST + " AND p.id=?",POST,id).stream().findFirst().orElse(null); }

    public List<Post> ownPosts(long owner) {
        return db.query(SELECT_POST.replace("AND NOT p.admin_hidden", "") + " AND p.owner_id=? ORDER BY p.published_at DESC,p.id DESC", POST, owner);
    }

    public Post postForViewer(long id, long viewer) {
        return db.query(SELECT_POST.replace("AND NOT p.admin_hidden", "AND (NOT p.admin_hidden OR p.owner_id=?)")
            + " AND p.id=?", POST, viewer, id).stream().findFirst().orElse(null);
    }

    public long addPost(long user, String title, String summary, String body, String category, Image image) {
        return db.queryForObject("""
            INSERT INTO posts(owner_id,title,summary,body,category,image_type,image) VALUES (?,?,?,?,?,?,?) RETURNING id
            """, Long.class,user,title,summary,body,category,image == null ? null : image.contentType(),
            image == null ? null : image.bytes());
    }

    public Image imageForViewer(long id, long viewer) {
        return db.query("SELECT image_type,image FROM posts WHERE id=? AND NOT archived AND (NOT admin_hidden OR owner_id=?) AND NOT is_test_data AND image IS NOT NULL",
            (rs,row) -> new Image(rs.getString(1),rs.getBytes(2)),id,viewer).stream().findFirst().orElse(null);
    }

    public List<Comment> commentsForViewer(long viewer) {
        return db.query("""
            SELECT c.*,u.nickname,(c.admin_hidden OR p.admin_hidden) AS hidden FROM comments c JOIN users u ON u.id=c.owner_id
            JOIN posts p ON p.id=c.post_id WHERE NOT p.archived AND NOT p.is_test_data AND NOT u.is_test_account
            AND ((NOT p.admin_hidden AND NOT c.admin_hidden) OR c.owner_id=?) ORDER BY c.created_at DESC,c.id DESC
            """, (rs,row) -> new Comment(rs.getLong("id"),rs.getLong("post_id"),rs.getLong("owner_id"),
                rs.getString("nickname"),rs.getString("body"),rs.getObject("created_at",OffsetDateTime.class),rs.getBoolean("hidden")),viewer);
    }

    public void addComment(long user, long post, String body) {
        db.update("INSERT INTO comments(owner_id,post_id,body) VALUES (?,?,?)",user,post,body);
    }

    public boolean deleteComment(long user, long id) {
        return db.update("DELETE FROM comments WHERE owner_id=? AND id=?",user,id) == 1;
    }

    public boolean deletePost(long user, long id) {
        return db.update("UPDATE posts SET archived=true WHERE owner_id=? AND id=? AND NOT archived", user, id) == 1;
    }

    public Map<Long,Reaction> reactions(long user) {
        return db.query("""
            SELECT r.post_id,r.kind FROM post_reactions r JOIN posts p ON p.id=r.post_id
            WHERE r.user_id=? AND NOT p.archived AND NOT p.admin_hidden AND NOT p.is_test_data
            """,rs -> {
            Map<Long,Reaction> result = new HashMap<>();
            while(rs.next()) {
                long id = rs.getLong(1);
                String kind = rs.getString(2);
                var previous = result.getOrDefault(id,new Reaction(false,false));
                result.put(id,new Reaction(previous.liked() || kind.equals("liked"),previous.saved() || kind.equals("saved")));
            }
            return result;
        },user);
    }

    public void reaction(long user, long post, String kind, boolean active) {
        if (active) db.update("INSERT INTO post_reactions(user_id,post_id,kind) VALUES (?,?,?) ON CONFLICT DO NOTHING",user,post,kind);
        else db.update("DELETE FROM post_reactions WHERE user_id=? AND post_id=? AND kind=?",user,post,kind);
    }
}

