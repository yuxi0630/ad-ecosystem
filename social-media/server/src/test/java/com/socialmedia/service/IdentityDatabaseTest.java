package com.socialmedia.service;

import com.socialmedia.dao.*;
import java.nio.file.*;
import java.sql.DriverManager;
import java.time.OffsetDateTime;
import java.time.temporal.ChronoUnit;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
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
                String ddl=Files.readString(Path.of("src/main/resources/schema.sql"));
                db.execute(ddl);
                db.execute(ddl); // Re-running the startup migration must preserve consent.
                var visitors=new VisitorDao(db);
                UUID legacy=UUID.randomUUID();
                db.update("INSERT INTO visitors(id,consent,pending_revoke) VALUES(?,'denied',true)",legacy);
                db.execute(ddl);
                assertTrue(visitors.get(legacy).pending());
                assertEquals(1,visitors.get(legacy).version());
                db.update("DELETE FROM visitors WHERE id=?",legacy);
                var users=new SocialDao(db);
                db.update("INSERT INTO users(username,password_hash,nickname,registration_channel,registration_recipient) VALUES('account_test','unused','测试','email','account@example.com')");
                var contact=users.pendingContact("account_test");
                assertTrue(contact.allowed());
                users.markContactPublished(contact.subject(),0);
                assertTrue(users.advertisingAuthorization("account_test").pending());
                users.markContactPublished(contact.subject(),1);
                assertTrue(users.accountAuthorized(contact.subject(),1));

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

                var events=new AdEventDao(db);
                UUID event=UUID.randomUUID(),delivery=UUID.randomUUID();
                var time=OffsetDateTime.now().truncatedTo(ChronoUnit.MILLIS);
                assertTrue(events.enqueue(id,"click",event,delivery,time));
                assertTrue(events.enqueue(id,"click",event,delivery,time));
                assertFalse(events.enqueue(id,"impression",event,delivery,time));
                assertEquals(List.of(event),new AdEventDao(db).pending());
                assertEquals(event,events.claim(event).eventId());
                assertNull(events.claim(event));
                events.retry(event); // Exercise the PostgreSQL backoff expression.
                db.update("UPDATE ad_event_outbox SET next_attempt=now()-interval '1 second' WHERE event_id=?",event);
                assertNotNull(events.claim(event));
                events.complete(event,true);
                assertTrue(events.pending().isEmpty());
                assertTrue(events.enqueue(id,"click",event,delivery,time));
                assertTrue(events.pending().isEmpty()); // Duplicate browser retry cannot reopen a sent event.
                events.expire();

            } finally { statement.execute("DROP SCHEMA "+schema+" CASCADE"); }
        }
    }
}
