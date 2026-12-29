package com.newsmedia.dao;

import java.util.List;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class NewsLikeDao {
    public record State(long count, boolean liked) {}
    public record LikedArticle(long id, String title, String category, String cover) {}
    private final JdbcTemplate db;
    public NewsLikeDao(JdbcTemplate db) { this.db = db; }
    public State state(long article, Long user) {
        return db.queryForObject("SELECT count(*),coalesce(bool_or(user_id=?),false) FROM article_likes WHERE article_id=?",
            (rs, row) -> new State(rs.getLong(1), rs.getBoolean(2)), user, article);
    }
    public void set(long article, long user, boolean liked) {
        if (liked) db.update("INSERT INTO article_likes(user_id,article_id) VALUES (?,?) ON CONFLICT DO NOTHING", user, article);
        else db.update("DELETE FROM article_likes WHERE user_id=? AND article_id=?", user, article);
    }
    public List<LikedArticle> articles(long user) {
        return db.query("""
            SELECT a.id,a.title,a.category,a.cover FROM article_likes l JOIN articles a ON a.id=l.article_id
            WHERE l.user_id=? AND NOT a.archived AND NOT a.admin_hidden AND NOT a.is_test_data ORDER BY l.created_at DESC,a.id DESC
            """, (rs, row) -> new LikedArticle(rs.getLong(1), rs.getString(2), rs.getString(3), rs.getString(4)), user);
    }
}
