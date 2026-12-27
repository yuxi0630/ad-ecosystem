package com.ecommerce.service;

import com.ecommerce.dao.*;
import java.sql.DriverManager;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.datasource.init.ResourceDatabasePopulator;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_IDENTITY_DB_TEST",matches="true")
class IdentityDatabaseTest {
    @Test void consentMigrationAndDurableState() throws Exception {
        String schema="identity_test_"+UUID.randomUUID().toString().replace("-","");
        String url=System.getenv("IDENTITY_TEST_DB_URL");
        String user=System.getenv("IDENTITY_TEST_DB_USER");
        try(var control=DriverManager.getConnection(url,user,"");var statement=control.createStatement()) {
            statement.execute("CREATE SCHEMA "+schema);
            try {
                var db=new JdbcTemplate(new DriverManagerDataSource(url+"?currentSchema="+schema,user,""));
                var initialization=new ResourceDatabasePopulator(new ClassPathResource("schema.sql"));
                initialization.execute(db.getDataSource());
                initialization.execute(db.getDataSource()); // Exercise the same parser as Spring Boot startup.
                var visitors=new VisitorDao(db);
                UUID legacy=UUID.randomUUID();
                db.update("INSERT INTO visitors(id,consent,pending_revoke) VALUES(?,'denied',true)",legacy);
                initialization.execute(db.getDataSource());
                assertTrue(visitors.get(legacy).pending());
                assertEquals(1,visitors.get(legacy).version());
                db.update("DELETE FROM visitors WHERE id=?",legacy);
                var users=new UserDao(db);
                db.update("INSERT INTO users(username,password_hash,nickname,role,registration_channel,registration_recipient) VALUES('account_test','unused','测试','CONSUMER','email','account@example.com')");
                var contact=users.pendingContact("account_test");
                assertTrue(contact.allowed());
                users.markContactPublished(contact.subject(),0);
                assertTrue(users.advertisingAuthorization("account_test").pending());
                users.markContactPublished(contact.subject(),1);
                assertTrue(users.accountAuthorized(contact.subject(),1));

                UUID cookieRejected=UUID.randomUUID(),browse=UUID.randomUUID();
                visitors.ensureVisitor(cookieRejected);
                assertTrue(visitors.choose(cookieRejected,"denied",null));
                visitors.reported(cookieRejected,1);
                long product=db.queryForObject("SELECT min(id) FROM products",Long.class);
                var browses=new BrowseDao(db);
                assertTrue(browses.add(new BrowseDao.Pending(browse,cookieRejected,product,OffsetDateTime.now(),contact.subject(),1,1)));
                assertEquals(browse,browses.pending().getFirst().eventId());
                db.update("UPDATE users SET advertising_allowed=false,advertising_version=2 WHERE username='account_test'");
                assertTrue(browses.pending().isEmpty());

                UUID id=UUID.randomUUID(),account=UUID.randomUUID();
                db.update("INSERT INTO visitors(id,consent,synced) VALUES(?,'granted',true)",id);
                assertEquals("unset",visitors.get(id).consent());
                assertFalse(visitors.get(id).allowed());
                assertTrue(visitors.choose(id,"granted",account));
                assertFalse(visitors.get(id).allowed());
                visitors.reported(id,1);
                assertTrue(visitors.get(id).allowed());
                assertFalse(visitors.get(id).synced());
                assertTrue(visitors.choose(id,"denied",account));
                assertFalse(visitors.get(id).allowed());
                assertTrue(visitors.get(id).pendingRevoke());
                assertFalse(visitors.choose(id,"granted",account));
                visitors.reported(id,1); // A delayed old acknowledgment must not acknowledge withdrawal.
                assertTrue(visitors.get(id).pendingRevoke());
                visitors.reported(id,2);
                assertTrue(visitors.choose(id,"granted",account));
                visitors.reported(id,2);
                assertFalse(visitors.get(id).allowed());
                visitors.reported(id,3);
                assertTrue(visitors.get(id).allowed());
                UUID state=UUID.randomUUID();
                assertTrue(visitors.start(id,state,"/"));
                assertEquals("/",visitors.callback(id,state));
                visitors.finish(id,state);
                assertTrue(visitors.get(id).synced());
                visitors.invalidateSync(id);
                assertTrue(visitors.get(id).needsSync());

            } finally { statement.execute("DROP SCHEMA "+schema+" CASCADE"); }
        }
    }
}
