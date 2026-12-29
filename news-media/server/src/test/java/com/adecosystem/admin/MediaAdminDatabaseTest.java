package com.adecosystem.admin;

import com.newsmedia.dao.NewsDao;
import com.newsmedia.dao.ReaderDao;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_ADMIN_DB_TEST", matches = "true")
class MediaAdminDatabaseTest {
    @Test void moderationPreservesContentButCannotRestoreAuthorDeletionsOrTestData() throws Exception {
        String schema = "admin_test_" + UUID.randomUUID().toString().replace("-", "");
        String prefix = "NEWS_MEDIA";
        String url = "jdbc:postgresql://" + System.getenv(prefix + "_DB_HOST") + ":" + System.getenv(prefix + "_DB_PORT") + "/" + System.getenv(prefix + "_DB_NAME");
        String username = System.getenv(prefix + "_DB_USERNAME"), password = System.getenv(prefix + "_DB_PASSWORD");
        try (var control = DriverManager.getConnection(url, username, password); var statement = control.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            try {
                var db = new JdbcTemplate(new DriverManagerDataSource(url + "?currentSchema=" + schema, username, password));
                String ddl = Files.readString(Path.of("src/main/resources/schema.sql"));
                db.execute(ddl);
                var admin = new MediaAdminDao(db, false);
                var publicDao = new NewsDao(db);
                var readerDao = new ReaderDao(db);
                long user = db.queryForObject("INSERT INTO users(username,password_hash,display_name) VALUES('ordinary_reader','$2a$12$fixture','读者') RETURNING id", Long.class);
                long testUser = db.queryForObject("INSERT INTO users(username,password_hash,display_name) VALUES('codex_browser_1228','$2a$12$fixture','联调测试账号') RETURNING id", Long.class);
                String category = db.queryForObject("SELECT name FROM news_categories ORDER BY position LIMIT 1", String.class);
                long content = 99001, testContent = 99002;
                db.update("INSERT INTO articles(id,title,category,author,published_at,cover,summary,body) VALUES(?, '可管理内容',?,'读者',now(),'/cover.jpg','摘要',?)", content, category, "完整正文\n第二段");
                db.update("INSERT INTO articles(id,title,category,author,published_at,cover,summary,body) VALUES(?, '测试内容',?,'联调测试账号',now(),'','测试摘要','测试正文')", testContent, category);
                long comment = db.queryForObject("INSERT INTO article_comments(user_id,article_id,body) VALUES(?,?,?) RETURNING id", Long.class, user, content, "可管理评论");
                long testComment = db.queryForObject("INSERT INTO article_comments(user_id,article_id,body) VALUES(?,?,?) RETURNING id", Long.class, testUser, content, "测试评论");

                db.execute(ddl); // Migration marks the exact known test account and its content.
                db.execute(ddl); // Re-running migrations must preserve moderation state and be safe.
                assertFalse(contains(admin.users(), testUser));
                assertFalse(contains(admin.content(), testContent));
                assertFalse(contains(admin.comments(), testComment));
                assertNull(admin.detail(testContent));
                assertFalse(admin.setUserEnabled(testUser, true));
                assertFalse(admin.setContentHidden(testContent, false));
                assertFalse(admin.setCommentHidden(testComment, true));
                assertNull(publicDao.article(testContent));

                assertTrue(admin.setCommentHidden(comment, true));
                assertTrue(contains(admin.comments(), comment));
                assertTrue(readerDao.ownComments("ordinary_reader").stream().anyMatch(item -> item.id() == comment && item.hidden()));
                assertTrue(readerDao.commentsForViewer(content, user).stream().anyMatch(item -> item.id() == comment && item.hidden()));
                assertTrue(readerDao.commentsForViewer(content, testUser).stream().noneMatch(item -> item.id() == comment));
                assertTrue(readerDao.commentsForViewer(content, 0).stream().noneMatch(item -> item.id() == comment));
                assertTrue(admin.setCommentHidden(comment, false));
                assertTrue(readerDao.commentsForViewer(content, 0).stream().anyMatch(item -> item.id() == comment));

                assertTrue(admin.setContentHidden(content, true));
                assertNull(publicDao.article(content));
                assertTrue(readerDao.ownComments("ordinary_reader").stream().anyMatch(item -> item.id() == comment && item.hidden()));
                assertNull(admin.image(content));
                assertEquals("完整正文\n第二段", admin.detail(content).get("body"));
                assertTrue(readerDao.commentsForViewer(content, 0).stream().noneMatch(item -> item.id() == comment));
                assertTrue(admin.setContentHidden(content, false));
                assertNotNull(publicDao.article(content));

                assertTrue(admin.setCommentHidden(comment, true));
                assertTrue(readerDao.deleteComment(comment, user));
                assertFalse(admin.setCommentHidden(comment, false));
                assertFalse(contains(admin.comments(), comment));
                assertTrue(readerDao.ownComments("ordinary_reader").stream().noneMatch(item -> item.id() == comment));
                assertTrue(admin.setContentHidden(content, true));
                assertEquals(1, db.update("UPDATE articles SET archived=true WHERE id=?", content));
                assertFalse(admin.setContentHidden(content, false));
                assertFalse(contains(admin.content(), content));
                assertNull(admin.detail(content));
                assertNull(admin.image(content));
            } finally { statement.execute("DROP SCHEMA " + schema + " CASCADE"); }
        }
    }

    private static boolean contains(List<Map<String, Object>> rows, long id) {
        return rows.stream().anyMatch(row -> ((Number) row.get("id")).longValue() == id);
    }
}
