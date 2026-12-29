package com.newsmedia.dao;

import com.newsmedia.model.Article;
import java.util.List;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class NewsDao {
    private static final String SELECT = """
        SELECT id,title,category,author,cover,summary,body,source_name,source_url,view_count,tags,
            to_char(published_at AT TIME ZONE 'Asia/Shanghai','YYYY-MM-DD HH24:MI') AS published_at
        FROM articles WHERE NOT archived AND NOT admin_hidden AND NOT is_test_data
        """;
    private static final RowMapper<Article> ROW = (rs, row) -> {
        var tags = rs.getArray("tags");
        try {
            return new Article(rs.getLong("id"),rs.getString("title"),rs.getString("category"),rs.getString("author"),
                rs.getString("published_at"),rs.getString("cover"),rs.getString("summary"),rs.getString("body"),
                rs.getString("source_name"),rs.getString("source_url"),rs.getLong("view_count"),
                List.of((String[])tags.getArray()));
        } finally {
            tags.free();
        }
    };
    private final JdbcTemplate db;
    public NewsDao(JdbcTemplate db) { this.db = db; }

    public List<String> categories() {
        return db.queryForList("SELECT name FROM news_categories ORDER BY position", String.class);
    }

    public List<Article> articles() { return db.query(SELECT + " ORDER BY articles.published_at DESC,id", ROW); }

    public Article article(long id) {
        return db.query(SELECT + " AND id=?", ROW, id).stream().findFirst().orElse(null);
    }

    public void recordView(long id) {
        db.update("UPDATE articles SET view_count=view_count+1 WHERE id=? AND NOT archived AND NOT admin_hidden AND NOT is_test_data", id);
    }
}

