package com.newsmedia.service;

import com.adecosystem.connection.*;
import java.nio.file.*;
import java.sql.DriverManager;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

@EnabledIfEnvironmentVariable(named="RUN_POSITION_DB_TEST",matches="true")
class MediaPositionsDatabaseTest {
    @Test void onlySiteAdministratorsCanConfigureAndOnlyAuthorizedPlatformCanRead() throws Exception {
        String schema="media_positions_test_"+UUID.randomUUID().toString().replace("-","");
        String url="jdbc:postgresql://"+System.getenv("NEWS_MEDIA_DB_HOST")+":"+System.getenv("NEWS_MEDIA_DB_PORT")+"/"+System.getenv("NEWS_MEDIA_DB_NAME");
        String user=System.getenv("NEWS_MEDIA_DB_USERNAME"),password=System.getenv("NEWS_MEDIA_DB_PASSWORD");
        try(var control=DriverManager.getConnection(url,user,password);var command=control.createStatement()) {
            command.execute("CREATE SCHEMA "+schema);
            try {
                var source=new DriverManagerDataSource(url+"?currentSchema="+schema,user,password);
                var db=new JdbcTemplate(source);
                var ddl=Files.readString(Path.of("src/main/resources/schema.sql"));db.execute(ddl);db.execute(ddl);
                db.update("INSERT INTO users(id,username,password_hash) VALUES(1,'owner','unused'),(2,'reader','unused')");
                db.update("INSERT INTO website_administrators(user_id) VALUES(1)");
                db.update("UPDATE users SET registration_channel='email',registration_recipient='reader@example.test',registration_contact_published=true,registration_contact_target='old-platform' WHERE username='reader'");
                var contacts=new com.newsmedia.dao.ReaderDao(db);
                assertNotNull(contacts.pendingContactForTarget("reader","new-platform"));
                assertTrue(contacts.advertisingAuthorizationForTarget("reader","new-platform").pending());
                var contact=contacts.pendingContactForTarget("reader","new-platform");
                contacts.markContactPublishedToTarget(contact.subject(),contact.version(),"new-platform");
                assertNull(contacts.pendingContactForTarget("reader","new-platform"));
                assertFalse(contacts.advertisingAuthorizationForTarget("reader","new-platform").pending());
                assertNotNull(contacts.pendingContactForTarget("reader","another-platform"));
                contacts.markContactPublishedToTarget(contact.subject(),contact.version()-1,"stale-platform");
                assertFalse(contacts.advertisingAuthorizationForTarget("reader","new-platform").pending());
                UUID request=UUID.randomUUID();
                db.update("INSERT INTO media_registration_consents(request_id,connection_token,administrator_id) VALUES(?,'token',1)",request);
                var connection=mock(SiteConnection.class);when(connection.credential()).thenReturn(new SiteConnection.Credential("key","secret"));
                var controller=new MediaPositionController(db,new MediaConnectionAccess(db),connection);
                var transaction=new TransactionTemplate(new DataSourceTransactionManager(source));
                var input=new MediaPositionController.Input("评论前广告","article-comments","信息流","600x300","DISABLED");
                assertThrows(ResponseStatusException.class,()->controller.list(null));
                assertThrows(ResponseStatusException.class,()->controller.save("article-comments",input,()->"reader"));
                assertThrows(ResponseStatusException.class,()->controller.catalog(new MediaPositionController.Grant(request,"wrong","key")));
                assertThrows(ResponseStatusException.class,()->controller.catalog(new MediaPositionController.Grant(request,"token","old-key")));
                long before=db.queryForObject("SELECT version FROM media_position_catalog",Long.class);
                assertThrows(ResponseStatusException.class,()->controller.save("feed",new MediaPositionController.Input("不合法尺寸","feed","信息流","640×320","ACTIVE"),()->"owner"));
                assertEquals(before,db.queryForObject("SELECT version FROM media_position_catalog",Long.class));

                transaction.executeWithoutResult(status -> controller.save("article-comments",input,()->"owner"));
                assertEquals(before+1,db.queryForObject("SELECT version FROM media_position_catalog",Long.class));
                assertEquals("600×300",db.queryForObject("SELECT m.size FROM media_ad_positions p JOIN media_position_mounts m ON m.code=p.mount_point WHERE p.code='article-comments'",String.class));
                assertEquals("DISABLED",db.queryForObject("SELECT status FROM media_ad_positions WHERE code='article-comments'",String.class));
                assertEquals(200,controller.catalog(new MediaPositionController.Grant(request,"token","key")).getStatusCode().value());
                assertThrows(ResponseStatusException.class,()->controller.save("unsupported",new MediaPositionController.Input("错误位置","unknown","信息流","600×300","ACTIVE"),()->"owner"));
                assertThrows(ResponseStatusException.class,()->controller.save("another",new MediaPositionController.Input("重复位置","feed","信息流","600×300","ACTIVE"),()->"owner"));
                db.update("UPDATE media_registration_consents SET positions_allowed=false");
                assertThrows(ResponseStatusException.class,()->controller.catalog(new MediaPositionController.Grant(request,"token","key")));
                assertEquals(4,db.queryForObject("SELECT count(*) FROM media_ad_positions",Integer.class));
            } finally { command.execute("DROP SCHEMA "+schema+" CASCADE"); }
        }
    }
}
