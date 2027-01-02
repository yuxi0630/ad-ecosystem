package com.ecommerce.service;

import com.adecosystem.security.VisitorIdentityLifecycle;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.mock.web.*;
import jakarta.servlet.http.Cookie;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_SECURITY_DB_TEST",matches="true")
class VisitorIdentityDatabaseTest {
    JdbcTemplate control,db;
    String schema;
    UUID visitor=UUID.randomUUID(),a=UUID.randomUUID(),b=UUID.randomUUID();
    @BeforeEach void setup() {
        String prefix="ECOMMERCE";
        String url="jdbc:postgresql://"+System.getenv(prefix+"_DB_HOST")+":"+System.getenv(prefix+"_DB_PORT")+"/"+System.getenv(prefix+"_DB_NAME");
        String user=System.getenv(prefix+"_DB_USERNAME"),password=System.getenv(prefix+"_DB_PASSWORD");
        control=new JdbcTemplate(new DriverManagerDataSource(url,user,password));
        schema="visitor_test_"+UUID.randomUUID().toString().replace("-","");
        control.execute("CREATE SCHEMA "+schema);
        db=new JdbcTemplate(new DriverManagerDataSource(url+"?currentSchema="+schema,user,password));
        db.execute("CREATE TABLE visitors(id UUID PRIMARY KEY,consent TEXT,consent_version BIGINT DEFAULT 1,reported_version BIGINT DEFAULT 1,pending_revoke BOOLEAN DEFAULT false,synced BOOLEAN DEFAULT true,fresh_identity BOOLEAN DEFAULT false)");
        db.execute("CREATE TABLE users(username TEXT,ad_subject UUID,advertising_allowed BOOLEAN DEFAULT true,advertising_version BIGINT DEFAULT 1,login_enabled BOOLEAN DEFAULT true,registration_contact_published BOOLEAN DEFAULT true)");
        db.execute("CREATE TABLE visitor_account_links(visitor_id UUID,account_subject UUID,account_version BIGINT,linked_at TIMESTAMPTZ,published_at TIMESTAMPTZ,PRIMARY KEY(visitor_id,account_subject))");
        db.update("INSERT INTO visitors(id,consent) VALUES(?,'granted')",visitor);
        db.update("INSERT INTO users(username,ad_subject) VALUES('alice',?),('bob',?)",a,b);
    }
    @AfterEach void cleanup() {if(control!=null && schema!=null) control.execute("DROP SCHEMA "+schema+" CASCADE");}
    MockHttpServletRequest request(UUID id) {
        var request=new MockHttpServletRequest();request.setCookies(new Cookie("ECOMMERCE_VISITOR",id.toString()));return request;
    }
    @Test void loginAndLogoutPreserveBrowserHistoryAndRotateOnlyTheTemporarySession() {
        var reports=new ArrayList<Map<String,Object>>();
        var lifecycle=new VisitorIdentityLifecycle(db,"ecommerce",false,reports::add);
        var response=new MockHttpServletResponse();
        lifecycle.login(request(visitor),response,"alice");lifecycle.login(request(visitor),response,"alice");
        assertEquals(1,db.queryForObject("SELECT count(*) FROM visitor_account_links",Integer.class));
        lifecycle.flush();lifecycle.flush();assertEquals(1,reports.size());
        OffsetDateTime.parse(reports.getFirst().get("linkedAt").toString());
        lifecycle.login(request(visitor),new MockHttpServletResponse(),"alice");
        lifecycle.flush();assertEquals(2,reports.size());
        lifecycle.logout(request(visitor),response,null);
        String header=response.getHeader("Set-Cookie");
        UUID next=UUID.fromString(header.substring(header.indexOf('=')+1,header.indexOf(';')));
        assertNotEquals(visitor,next);assertTrue(header.startsWith("ECOMMERCE_VISITOR_SESSION="));
        assertTrue(header.contains("HttpOnly"));assertTrue(header.contains("Path=/api"));
        assertEquals(1,db.queryForObject("SELECT count(*) FROM visitors",Integer.class));
        assertEquals("granted",db.queryForObject("SELECT consent FROM visitors WHERE id=?",String.class,visitor));
        lifecycle.login(request(visitor),new MockHttpServletResponse(),"alice");
        assertEquals(1,db.queryForObject("SELECT count(*) FROM visitor_account_links WHERE account_subject=?",Integer.class,a));
    }
    @Test void switchingAccountsKeepsTheBrowserAndIndependentLoginBoundaries() {
        var lifecycle=new VisitorIdentityLifecycle(db,"ecommerce",false,link->{});
        lifecycle.login(request(visitor),new MockHttpServletResponse(),"alice");
        var response=new MockHttpServletResponse();lifecycle.login(request(visitor),response,"bob");
        assertNull(response.getHeader("Set-Cookie"));
        assertEquals(2,db.queryForObject("SELECT count(*) FROM visitor_account_links WHERE visitor_id=?",Integer.class,visitor));
        assertEquals(1,db.queryForObject("SELECT count(*) FROM visitor_account_links WHERE account_subject=?",Integer.class,a));
    }
    @Test void declinedConsentDoesNotCreateALinkAndReportingRetries() {
        var calls=new java.util.concurrent.atomic.AtomicInteger();
        var lifecycle=new VisitorIdentityLifecycle(db,"ecommerce",false,link->{
            if(calls.incrementAndGet()==1) throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE);
        });
        db.update("UPDATE visitors SET consent='denied' WHERE id=?",visitor);
        lifecycle.login(request(visitor),new MockHttpServletResponse(),"alice");
        assertEquals(0,db.queryForObject("SELECT count(*) FROM visitor_account_links",Integer.class));
        db.update("UPDATE visitors SET consent='granted' WHERE id=?",visitor);
        lifecycle.login(request(visitor),new MockHttpServletResponse(),"alice");
        lifecycle.flush();assertEquals(1,db.queryForObject("SELECT count(*) FROM visitor_account_links WHERE published_at IS NULL",Integer.class));
        lifecycle.flush();assertEquals(0,db.queryForObject("SELECT count(*) FROM visitor_account_links WHERE published_at IS NULL",Integer.class));
    }
    @Test void migrationLinksOnlyUnambiguousLegacyVisitorsAndIsIdempotent() {
        db.execute("CREATE TABLE browse_records(visitor_id UUID,account_subject UUID,occurred_at TIMESTAMPTZ)");
        UUID shared=UUID.randomUUID();
        db.update("INSERT INTO browse_records VALUES(?,?,now()),(?,?,now()),(?,?,now())",visitor,a,shared,a,shared,b);
        var lifecycle=new VisitorIdentityLifecycle(db,"ecommerce",false,null);
        lifecycle.migrate();lifecycle.migrate();
        assertEquals(1,db.queryForObject("SELECT count(*) FROM visitor_account_links",Integer.class));
        assertEquals(a,db.queryForObject("SELECT account_subject FROM visitor_account_links WHERE visitor_id=?",UUID.class,visitor));
        assertEquals(0,db.queryForObject("SELECT count(*) FROM visitor_account_links WHERE visitor_id=?",Integer.class,shared));
    }
}
