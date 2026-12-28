package com.adplatform.service;

import com.adplatform.dao.InterestDao;
import java.nio.file.*;
import java.sql.DriverManager;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.jdbc.datasource.DataSourceTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_INTEREST_DB_TEST",matches="true")
class InterestOwnershipDatabaseTest {
    @Test void migrationKeepsAnonymousHistoryAndRebuildsLegacyProfilesIdempotently() throws Exception {
        String schema="interest_test_"+UUID.randomUUID().toString().replace("-","");
        String url="jdbc:postgresql://"+System.getenv("AD_PLATFORM_DB_HOST")+":"+
            System.getenv("AD_PLATFORM_DB_PORT")+"/"+System.getenv("AD_PLATFORM_DB_NAME");
        String user=System.getenv("AD_PLATFORM_DB_USERNAME"),password=System.getenv("AD_PLATFORM_DB_PASSWORD");
        try(var control=DriverManager.getConnection(url,user,password);var statement=control.createStatement()) {
            statement.execute("CREATE SCHEMA "+schema);
            try {
                var source=new DriverManagerDataSource(url+"?currentSchema="+schema,user,password);
                var db=new JdbcTemplate(source);
                db.execute(Files.readString(Path.of("src/main/resources/schema.sql")));
                UUID site=UUID.randomUUID(),browser=UUID.randomUUID(),account=UUID.randomUUID(),onlyAccountBrowser=UUID.randomUUID();
                db.update("INSERT INTO accounts(id,username,password_hash,role) VALUES(1,'test','unused','ADVERTISER')");
                db.update("""
                    INSERT INTO members(id,account_id,member_name,member_type,website_name,website_url)
                    VALUES(1,1,'test','ADVERTISER','test','https://shop.example')
                    """);
                db.update("INSERT INTO site_credentials(member_id,site_id,api_key,secret_ciphertext,status) VALUES(1,?,'test','unused','ACTIVE')",site);
                for(UUID id:List.of(browser,account,onlyAccountBrowser)) {
                    db.update("INSERT INTO platform_visitors(id) VALUES(?)",id);
                    db.update("INSERT INTO user_interest_profiles(visitor_id,categories,tags) VALUES(?,'{\"旧数据\":1}','{}')",id);
                }
                var dao=new InterestDao(db);
                var now=OffsetDateTime.now();
                dao.insert(UUID.randomUUID(),browser,null,new com.adplatform.model.BrowseEvent(site,1,"匿名",List.of("匿名标签"),now));
                dao.insert(UUID.randomUUID(),browser,account,new com.adplatform.model.BrowseEvent(site,2,"账号",List.of("账号标签"),now));
                dao.insert(UUID.randomUUID(),onlyAccountBrowser,account,new com.adplatform.model.BrowseEvent(site,3,"账号",List.of("账号标签"),now));
                var service=new InterestService(dao,null,null,new ObjectMapper(),null,2,30);
                var transaction=new TransactionTemplate(new DataSourceTransactionManager(source));
                assertThrows(IllegalStateException.class,() -> transaction.executeWithoutResult(status -> {
                    service.migrateLegacyProfiles();
                    throw new IllegalStateException("test rollback");
                }));
                assertEquals(2,db.queryForObject("SELECT count(*) FROM browse_events WHERE account_profile_id IS NOT NULL AND platform_visitor_id<>account_profile_id",Integer.class));
                transaction.executeWithoutResult(status -> service.migrateLegacyProfiles());
                assertEquals(3,db.queryForObject("SELECT count(*) FROM browse_events",Integer.class));
                assertEquals(0,db.queryForObject("SELECT count(*) FROM browse_events WHERE account_profile_id IS NOT NULL AND platform_visitor_id<>account_profile_id",Integer.class));
                assertEquals(1,dao.history(browser,now.minusDays(30)).size());
                assertEquals(2,dao.history(account,now.minusDays(30)).size());
                assertEquals(0,dao.history(onlyAccountBrowser,now.minusDays(30)).size());
                assertEquals("{\"匿名\": 1.0}",db.queryForObject("SELECT categories::text FROM user_interest_profiles WHERE visitor_id=?",String.class,browser));
                assertEquals("{\"账号\": 1.0}",db.queryForObject("SELECT categories::text FROM user_interest_profiles WHERE visitor_id=?",String.class,account));
                assertEquals(0,db.queryForObject("SELECT count(*) FROM user_interest_profiles WHERE visitor_id=?",Integer.class,onlyAccountBrowser));
                var before=db.queryForList("SELECT * FROM user_interest_profiles ORDER BY visitor_id");
                transaction.executeWithoutResult(status -> service.migrateLegacyProfiles());
                assertEquals(before,db.queryForList("SELECT * FROM user_interest_profiles ORDER BY visitor_id"));
            } finally { statement.execute("DROP SCHEMA "+schema+" CASCADE"); }
        }
    }
}
