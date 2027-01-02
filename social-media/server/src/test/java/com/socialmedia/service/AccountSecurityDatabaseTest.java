package com.socialmedia.service;

import com.adecosystem.security.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import java.util.concurrent.*;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.mock.web.*;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_SECURITY_DB_TEST",matches="true")
class AccountSecurityDatabaseTest {
    String schema;
    JdbcTemplate control,db;
    DriverManagerDataSource source;
    final String table="users";
    final String application="social-media";
    final String loginPath="/api/auth/login";
    final String passwordPath="/api/account/password";
    final TestClock clock=new TestClock();
    AccountSecurity security;
    @BeforeEach void setup() throws Exception {
        String prefix="SOCIAL_MEDIA";
        String url="jdbc:postgresql://"+System.getenv(prefix+"_DB_HOST")+":"+System.getenv(prefix+"_DB_PORT")+"/"+System.getenv(prefix+"_DB_NAME");
        String user=System.getenv(prefix+"_DB_USERNAME"),password=System.getenv(prefix+"_DB_PASSWORD");
        control=new JdbcTemplate(new DriverManagerDataSource(url,user,password));
        schema="security_test_"+UUID.randomUUID().toString().replace("-","");control.execute("CREATE SCHEMA "+schema);
        source=new DriverManagerDataSource(url+"?currentSchema="+schema,user,password);db=new JdbcTemplate(source);
        db.execute("CREATE TABLE "+table+"(id BIGINT PRIMARY KEY,username VARCHAR(64) UNIQUE NOT NULL,password_hash VARCHAR(100) NOT NULL)");
        String ddl=Files.readString(Path.of("src/main/resources/schema.sql"));
        int start=ddl.lastIndexOf("-- Persistent login lockout");
        int end=ddl.indexOf(";",ddl.indexOf("CREATE INDEX IF NOT EXISTS login_attempts_expiry_idx",start))+1;
        String migration=ddl.substring(start,end);db.execute(migration);db.execute(migration);
        db.update("INSERT INTO "+table+"(id,username,password_hash) VALUES(1,'alice','old'),(2,'bob','old')");
        security=new AccountSecurity(db,new DataSourceTransactionManager(source),table,clock);
    }
    @AfterEach void cleanup() {
        SecurityContextHolder.clearContext();if(control!=null && schema!=null) control.execute("DROP SCHEMA "+schema+" CASCADE");
    }
    @Test void locksAfterFiveFailuresSurvivesRestartAndExpiresWithoutExtension() {
        for(int i=0;i<4;i++) assertFalse(security.login("alice",()->401).locked());
        assertEquals(new AccountSecurity.Attempt(true,600,5),security.login("alice",()->401));
        var restarted=new AccountSecurity(db,new DataSourceTransactionManager(source),table,clock);
        assertTrue(restarted.login("alice",()->{fail("Locked account must not check its password");return 200;}).locked());
        assertFalse(security.login("bob",()->200).locked());
        clock.advance(Duration.ofSeconds(599));assertTrue(restarted.login("alice",()->200).locked());
        clock.advance(Duration.ofSeconds(1));assertFalse(restarted.login("alice",()->200).locked());
        assertEquals(0,db.queryForObject("SELECT count(*) FROM login_attempts WHERE username='alice'",Integer.class));
    }
    @Test void successfulLoginClearsConsecutiveFailuresAndServerErrorsDoNotCount() {
        for(int i=0;i<4;i++) security.login("alice",()->401);
        security.login("alice",()->200);
        for(int i=0;i<4;i++) assertFalse(security.login("alice",()->401).locked());
        assertFalse(security.login("alice",()->503).locked());
        assertFalse(security.login("alice",()->403).locked());
        assertEquals(4,db.queryForObject("SELECT failures FROM login_attempts WHERE username='alice'",Integer.class));
        assertEquals(new AccountSecurity.Attempt(true,600,5),security.login("alice",()->401));
    }
    @Test void parallelAttemptsCannotBypassTheFiveAttemptLimit() throws Exception {
        var calls=new AtomicInteger();
        try(var workers=Executors.newFixedThreadPool(8)) {
            var futures=new ArrayList<Future<AccountSecurity.Attempt>>();
            for(int i=0;i<12;i++) futures.add(workers.submit(()->security.login("alice",()->{calls.incrementAndGet();return 401;})));
            for(var future:futures) future.get(10,TimeUnit.SECONDS);
        }
        assertEquals(5,calls.get());
    }
    @Test void failedPasswordChangesRollBackAndConcurrentOldSessionsCannotChangeAgain() {
        var stamp=security.stamp("alice");
        assertFalse(security.changePassword("alice",stamp,()->{db.update("UPDATE "+table+" SET password_hash='wrong' WHERE id=1");return 400;}));
        assertEquals("old",db.queryForObject("SELECT password_hash FROM "+table+" WHERE id=1",String.class));
        assertEquals(stamp,security.stamp("alice"));
        assertTrue(security.changePassword("alice",stamp,()->{db.update("UPDATE "+table+" SET password_hash='new' WHERE id=1");return 204;}));
        assertNotEquals(stamp,security.stamp("alice"));
        assertThrows(AccountSecurity.ExpiredSession.class,()->security.changePassword("alice",stamp,()->204));
        assertEquals(0,security.stamp("bob").version());
    }
    @Test void httpFilterReturns429WithRetryAfterAndRevokesBothBrowserSessions() throws Exception {
        var filter=new AccountSecurityFilter(security,new ObjectMapper(),application);
        for(int i=0;i<5;i++) {
            var request=new MockHttpServletRequest("POST",loginPath);request.setContentType("application/json");request.setContent("{\"username\":\"alice\",\"password\":\"wrong\"}".getBytes());
            var response=new MockHttpServletResponse();
            filter.doFilter(request,response,(q,s)->{((jakarta.servlet.http.HttpServletResponse)s).setStatus(401);s.getWriter().write("wrong password");});
            assertEquals(i==4?429:401,response.getStatus());
            if(i<4) assertTrue(response.getContentAsString().contains("已输错"+(i+1)+"次，还剩"+(4-i)+"次机会"));
            if(i==4) {assertEquals("600",response.getHeader("Retry-After"));assertTrue(response.getContentAsString().contains("TOO_MANY_REQUESTS"));assertFalse(response.getContentAsString().contains("wrong password"));}
        }
        clock.advance(Duration.ofMinutes(10));
        var first=login(filter);SecurityContextHolder.clearContext();var second=login(filter);
        var change=new MockHttpServletRequest("PUT",passwordPath);change.setSession(first);
        authenticate();var result=new MockHttpServletResponse();
        filter.doFilter(change,result,(q,s)->{db.update("UPDATE "+table+" SET password_hash='new' WHERE id=1");((jakarta.servlet.http.HttpServletResponse)s).setStatus(204);});
        assertEquals(204,result.getStatus());assertTrue(first.isInvalid());
        var protectedRequest=new MockHttpServletRequest("GET","/api/protected");protectedRequest.setSession(second);authenticate();
        var denied=new MockHttpServletResponse();filter.doFilter(protectedRequest,denied,(q,s)->fail("Old browser session reached protected handler"));
        assertEquals(401,denied.getStatus());assertTrue(second.isInvalid());
        SecurityContextHolder.clearContext();assertNotNull(login(filter));
    }
    @Test void shortNonstandardAndLongUsernamesStillCountTowardLockout() throws Exception {
        var filter=new AccountSecurityFilter(security,new ObjectMapper(),application);
        for(String username:new String[]{"a","用户名","x".repeat(100)}) {
            for(int attempt=1;attempt<=6;attempt++) {
                var request=new MockHttpServletRequest("POST",loginPath);
                request.setContentType("application/json");
                request.setContent(new ObjectMapper().writeValueAsBytes(Map.of("username",username,"password","1")));
                var response=new MockHttpServletResponse();
                int current=attempt;
                filter.doFilter(request,response,(q,s)->{
                    assertTrue(current<=5,"Locked usernames must not reach authentication");
                    ((jakarta.servlet.http.HttpServletResponse)s).setStatus(401);
                });
                assertEquals(attempt>=5?429:401,response.getStatus());
                if(attempt<5) assertTrue(response.getContentAsString().contains("已输错"+attempt+"次，还剩"+(5-attempt)+"次机会"));
            }
        }
    }
    private MockHttpSession login(AccountSecurityFilter filter) throws Exception {
        var request=new MockHttpServletRequest("POST",loginPath);request.setContentType("application/json");request.setContent("{\"username\":\"alice\",\"password\":\"correct\"}".getBytes());
        var response=new MockHttpServletResponse();filter.doFilter(request,response,(q,s)->{authenticate();q.getServletContext();((jakarta.servlet.http.HttpServletRequest)q).getSession();((jakarta.servlet.http.HttpServletResponse)s).setStatus(200);});
        assertEquals(200,response.getStatus());return (MockHttpSession)request.getSession(false);
    }
    private void authenticate() {SecurityContextHolder.getContext().setAuthentication(UsernamePasswordAuthenticationToken.authenticated("alice",null,List.of()));}
    private static class TestClock extends Clock {
        private Instant now=Instant.parse("2026-01-01T00:00:00Z");
        void advance(Duration duration) {now=now.plus(duration);}
        @Override public ZoneId getZone() {return ZoneOffset.UTC;}
        @Override public Clock withZone(ZoneId zone) {return this;}
        @Override public Instant instant() {return now;}
    }
}
