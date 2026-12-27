package com.adplatform.service;

import com.adplatform.dao.IdentityDao;
import com.adplatform.dao.AccountContactDao;
import java.nio.file.*;
import java.sql.DriverManager;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_IDENTITY_DB_TEST",matches="true")
class ConsentDatabaseTest {
    @Test void staleConsentCannotRestoreWithdrawalOrEraseNewHistory() throws Exception {
        String schema="identity_test_"+UUID.randomUUID().toString().replace("-","");
        String url=System.getenv("IDENTITY_TEST_DB_URL"),user=System.getenv("IDENTITY_TEST_DB_USER");
        try(var control=DriverManager.getConnection(url,user,"");var statement=control.createStatement()) {
            statement.execute("CREATE SCHEMA "+schema);
            try {
                var db=new JdbcTemplate(new DriverManagerDataSource(url+"?currentSchema="+schema,user,""));
                String ddl=Files.readString(Path.of("src/main/resources/schema.sql"));
                db.execute(ddl);
                db.execute(ddl);
                UUID site=UUID.randomUUID(),local=UUID.randomUUID(),account=UUID.randomUUID();
                db.update("INSERT INTO accounts(id,username,password_hash,role) VALUES(1,'test','unused','ADVERTISER')");
                db.update("""
                    INSERT INTO members(id,account_id,member_name,member_type,website_name,website_url)
                    VALUES(1,1,'test','ADVERTISER','test','https://shop.example')
                    """);
                db.update("INSERT INTO site_credentials(member_id,site_id,api_key,secret_ciphertext,status) VALUES(1,?,'test','unused','ACTIVE')",site);
                var dao=new IdentityDao(db);
                assertFalse(dao.lockConsented(site,local));
                assertTrue(dao.consent(site,local,true,1));
                assertTrue(dao.lockConsented(site,local,1));
                assertFalse(dao.lockConsented(site,local,2));
                assertTrue(dao.consent(site,local,false,2));
                assertFalse(dao.consent(site,local,true,1));
                assertFalse(dao.lockConsented(site,local));
                assertTrue(dao.consent(site,local,true,3));
                assertFalse(dao.consent(site,local,false,2));
                assertTrue(dao.lockConsented(site,local,3));
                assertFalse(dao.lockConsented(site,local,1));
                UUID browser=UUID.randomUUID();
                dao.createVisitor(browser);
                dao.ensureProfile(account);
                dao.associate(site,local,browser);
                db.update("""
                    INSERT INTO browse_events(site_id,event_id,platform_visitor_id,account_profile_id,product_id,category,tags,occurred_at)
                    VALUES(?,?,?,?,1,'test',ARRAY['tag'],now())
                    """,site,UUID.randomUUID(),browser,account);
                db.update("INSERT INTO user_interest_profiles(visitor_id,categories,tags) VALUES(?,'{}','{}'),(?,'{}','{}')",browser,account);
                dao.revoke(site,local);
                assertNull(dao.resolve(site,local));
                assertEquals(1,db.queryForObject("SELECT count(*) FROM browse_events",Integer.class));
                assertEquals(0,db.queryForObject("SELECT count(*) FROM user_interest_profiles",Integer.class));
                dao.clearAccount(account);
                assertEquals(0,db.queryForObject("SELECT count(*) FROM browse_events",Integer.class));
                db.update("UPDATE members SET review_status='APPROVED' WHERE id=1");
                UUID mediaSite=UUID.randomUUID(),mediaAccount=UUID.randomUUID();
                db.update("INSERT INTO accounts(id,username,password_hash,role) VALUES(2,'media','unused','PUBLISHER')");
                db.update("""
                    INSERT INTO members(id,account_id,member_name,member_type,website_name,website_url,review_status)
                    VALUES(2,2,'media','PUBLISHER','media','https://news.example','APPROVED')
                    """);
                db.update("INSERT INTO site_credentials(member_id,site_id,api_key,secret_ciphertext,status) VALUES(2,?,'media','unused','ACTIVE')",mediaSite);
                var contacts=new AccountContactDao(db);
                assertTrue(contacts.register(site,account,"email","matching-key",account,true,1));
                assertTrue(contacts.register(mediaSite,mediaAccount,"email","matching-key",null,true,1));
                assertEquals(account,contacts.linkedProfile(mediaSite,mediaAccount));
                assertTrue(dao.lockAccountConsented(site,account,1));
                assertTrue(contacts.register(mediaSite,mediaAccount,"email","matching-key",null,false,2));
                assertNull(contacts.linkedProfile(mediaSite,mediaAccount));
                assertFalse(contacts.register(mediaSite,mediaAccount,"email","matching-key",null,true,1));
                assertNull(contacts.linkedProfile(mediaSite,mediaAccount));
                assertTrue(contacts.register(mediaSite,mediaAccount,"email","matching-key",null,true,3));
                assertEquals(account,contacts.linkedProfile(mediaSite,mediaAccount));
                assertTrue(contacts.register(site,account,"email","matching-key",account,false,2));
                assertFalse(dao.lockAccountConsented(site,account,1));
                assertNull(contacts.linkedProfile(mediaSite,mediaAccount));
            } finally { statement.execute("DROP SCHEMA "+schema+" CASCADE"); }
        }
    }
}
