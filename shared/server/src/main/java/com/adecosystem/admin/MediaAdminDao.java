package com.adecosystem.admin;

import java.util.List;
import java.util.Map;
import org.springframework.jdbc.core.JdbcTemplate;

/** SQL identifiers come only from the site's fixed configuration, never request input. */
public class MediaAdminDao {
    public record Image(String contentType, byte[] bytes) {}
    private final JdbcTemplate db;
    private final boolean social;

    public MediaAdminDao(JdbcTemplate db, boolean social) {
        this.db = db;
        this.social = social;
    }

    public List<Map<String, Object>> users() {
        String name = social ? "nickname" : "COALESCE(display_name,username)";
        return db.queryForList("SELECT u.id,u.username," + name + " AS name,u.login_enabled AS enabled,"
            + "EXISTS(SELECT 1 FROM website_administrators a WHERE a.user_id=u.id) AS administrator "
            + "FROM users u WHERE password_hash LIKE '$2%' AND NOT u.is_test_account ORDER BY u.id DESC");
    }

    public boolean setUserEnabled(long id, boolean enabled) {
        // Protect every administrator, including the current account, against accidental lockout.
        return db.update("""
            UPDATE users SET login_enabled=?,security_version=security_version+1
            WHERE id=? AND password_hash LIKE '$2%' AND NOT is_test_account AND login_enabled<>?
            AND NOT EXISTS(SELECT 1 FROM website_administrators WHERE user_id=users.id)
            """, enabled, id, enabled) == 1;
    }

    public List<Map<String, Object>> content() {
        String table = social ? "posts" : "articles";
        String author = social ? "COALESCE((SELECT nickname FROM users WHERE id=c.owner_id),c.seed_author)" : "c.author";
        return db.queryForList("SELECT c.id,c.title,c.category," + author + " AS author,c.admin_hidden AS hidden,"
            + "to_char(c.published_at AT TIME ZONE 'Asia/Shanghai','YYYY-MM-DD HH24:MI') AS published "
            + "FROM " + table + " c WHERE NOT c.archived AND NOT c.is_test_data ORDER BY c.published_at DESC,c.id DESC");
    }

    public boolean setContentHidden(long id, boolean hidden) {
        return db.update("UPDATE " + (social ? "posts" : "articles")
            + " SET admin_hidden=? WHERE id=? AND NOT archived AND NOT is_test_data AND admin_hidden<>?", hidden, id, hidden) == 1;
    }

    public Map<String, Object> detail(long id) {
        String cover = social ? "CASE WHEN c.image IS NULL THEN c.seed_cover ELSE '/api/admin/content/' || c.id || '/image' END" : "c.cover";
        String author = social ? "COALESCE((SELECT nickname FROM users WHERE id=c.owner_id),c.seed_author)" : "c.author";
        return db.queryForList("SELECT c.id,c.title,c.category,c.summary,c.body,c.admin_hidden AS hidden,"
            + (social ? "" : "c.source_name AS \"sourceName\",c.view_count AS \"viewCount\",")
            + author + " AS author," + cover + " AS cover,"
            + "to_char(c.published_at AT TIME ZONE 'Asia/Shanghai','YYYY-MM-DD HH24:MI') AS published "
            + "FROM " + (social ? "posts" : "articles") + " c WHERE c.id=? AND NOT c.archived AND NOT c.is_test_data", id)
            .stream().findFirst().orElse(null);
    }

    public Image image(long id) {
        if (!social) return null;
        return db.query("SELECT image_type,image FROM posts WHERE id=? AND NOT archived AND NOT is_test_data AND image IS NOT NULL",
            (rs, row) -> new Image(rs.getString(1), rs.getBytes(2)), id).stream().findFirst().orElse(null);
    }

    public List<Map<String, Object>> comments() {
        String table = social ? "comments" : "article_comments";
        String content = social ? "posts" : "articles";
        String owner = social ? "owner_id" : "user_id";
        String target = social ? "post_id" : "article_id";
        String name = social ? "u.nickname" : "COALESCE(u.display_name,u.username)";
        return db.queryForList("SELECT c.id,c.body,c.admin_hidden AS hidden," + name + " AS author,p.title,"
            + "to_char(c.created_at AT TIME ZONE 'Asia/Shanghai','YYYY-MM-DD HH24:MI') AS published FROM "
            + table + " c JOIN users u ON u.id=c." + owner + " JOIN " + content + " p ON p.id=c." + target
            + " WHERE NOT p.archived AND NOT p.is_test_data AND NOT u.is_test_account ORDER BY c.created_at DESC,c.id DESC");
    }

    public boolean setCommentHidden(long id, boolean hidden) {
        String table = social ? "comments" : "article_comments";
        String content = social ? "posts" : "articles";
        String target = social ? "post_id" : "article_id";
        String owner = social ? "owner_id" : "user_id";
        return db.update("UPDATE " + table + " c SET admin_hidden=? WHERE c.id=? AND c.admin_hidden<>? "
            + "AND EXISTS(SELECT 1 FROM " + content + " p WHERE p.id=c." + target + " AND NOT p.archived AND NOT p.is_test_data) "
            + "AND EXISTS(SELECT 1 FROM users u WHERE u.id=c." + owner + " AND NOT u.is_test_account)", hidden, id, hidden) == 1;
    }
}
