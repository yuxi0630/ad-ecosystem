package com.adecosystem.admin;

import com.socialmedia.dao.SocialDao;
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
        String prefix = "SOCIAL_MEDIA";
        String url = "jdbc:postgresql://" + System.getenv(prefix + "_DB_HOST") + ":" + System.getenv(prefix + "_DB_PORT") + "/" + System.getenv(prefix + "_DB_NAME");
        String username = System.getenv(prefix + "_DB_USERNAME"), password = System.getenv(prefix + "_DB_PASSWORD");
        try (var control = DriverManager.getConnection(url, username, password); var statement = control.createStatement()) {
            statement.execute("CREATE SCHEMA " + schema);
            try {
                var db = new JdbcTemplate(new DriverManagerDataSource(url + "?currentSchema=" + schema, username, password));
                String ddl = Files.readString(Path.of("src/main/resources/schema.sql"));
                db.execute(ddl);
                var admin = new MediaAdminDao(db, true);
                var publicDao = new SocialDao(db);
                long user = db.queryForObject("INSERT INTO users(username,password_hash,nickname) VALUES('ordinary_reader','$2a$12$fixture','读者') RETURNING id", Long.class);
                long testUser = db.queryForObject("INSERT INTO users(username,password_hash,nickname) VALUES('codex_browser_1228','$2a$12$fixture','联调测试账号') RETURNING id", Long.class);
                String category = db.queryForObject("SELECT name FROM content_categories ORDER BY position LIMIT 1", String.class);
                long content = publicDao.addPost(user, "可管理内容", "摘要", "完整正文\n第二段", category, new com.socialmedia.model.SocialModels.Image("image/png", new byte[12]));
                long testContent = publicDao.addPost(testUser, "测试内容", "测试摘要", "测试正文", category, null);
                long comment = db.queryForObject("INSERT INTO comments(owner_id,post_id,body) VALUES(?,?,?) RETURNING id", Long.class, user, content, "可管理评论");
                long testComment = db.queryForObject("INSERT INTO comments(owner_id,post_id,body) VALUES(?,?,?) RETURNING id", Long.class, testUser, content, "测试评论");

                db.execute(ddl); // Migration marks the exact known test account and its content.
                db.execute(ddl); // Re-running migrations must preserve moderation state and be safe.
                assertFalse(contains(admin.users(), testUser));
                assertFalse(contains(admin.content(), testContent));
                assertFalse(contains(admin.comments(), testComment));
                assertNull(admin.detail(testContent));
                assertFalse(admin.setUserEnabled(testUser, true));
                assertFalse(admin.setContentHidden(testContent, false));
                assertFalse(admin.setCommentHidden(testComment, true));
                assertNull(publicDao.post(testContent));

                assertTrue(admin.setCommentHidden(comment, true));
                assertTrue(contains(admin.comments(), comment));
                assertTrue(publicDao.commentsForViewer(user).stream().anyMatch(item -> item.id() == comment && item.hidden()));
                assertTrue(publicDao.commentsForViewer(testUser).stream().noneMatch(item -> item.id() == comment));
                assertTrue(publicDao.commentsForViewer(0).stream().noneMatch(item -> item.id() == comment));
                assertTrue(admin.setCommentHidden(comment, false));
                assertTrue(publicDao.commentsForViewer(0).stream().anyMatch(item -> item.id() == comment));

                assertTrue(admin.setContentHidden(content, true));
                assertNull(publicDao.post(content));
                assertTrue(publicDao.postForViewer(content, user).hidden());
                assertTrue(publicDao.ownPosts(user).stream().anyMatch(item -> item.id() == content && item.hidden()));
                assertNull(publicDao.postForViewer(content, testUser));
                assertNotNull(publicDao.imageForViewer(content, user));
                assertNull(publicDao.imageForViewer(content, testUser));
                assertNull(publicDao.imageForViewer(content, 0));
                assertNotNull(admin.image(content));
                assertEquals("完整正文\n第二段", admin.detail(content).get("body"));
                assertTrue(publicDao.commentsForViewer(0).stream().noneMatch(item -> item.id() == comment));
                assertTrue(admin.setContentHidden(content, false));
                assertNotNull(publicDao.post(content));

                assertTrue(admin.setCommentHidden(comment, true));
                assertTrue(publicDao.deleteComment(user, comment));
                assertFalse(admin.setCommentHidden(comment, false));
                assertFalse(contains(admin.comments(), comment));
                assertTrue(admin.setContentHidden(content, true));
                assertTrue(publicDao.deletePost(user, content));
                assertFalse(admin.setContentHidden(content, false));
                assertFalse(contains(admin.content(), content));
                assertNull(admin.detail(content));
                assertNull(admin.image(content));
                assertNull(publicDao.postForViewer(content, user));
                assertNull(publicDao.imageForViewer(content, user));
                assertTrue(publicDao.ownPosts(user).stream().noneMatch(item -> item.id() == content));
            } finally { statement.execute("DROP SCHEMA " + schema + " CASCADE"); }
        }
    }

    private static boolean contains(List<Map<String, Object>> rows, long id) {
        return rows.stream().anyMatch(row -> ((Number) row.get("id")).longValue() == id);
    }
}
