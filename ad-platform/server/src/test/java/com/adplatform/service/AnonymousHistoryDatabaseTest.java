package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.model.*;
import java.nio.file.*;
import java.time.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named="RUN_SECURITY_DB_TEST",matches="true")
class AnonymousHistoryDatabaseTest {
    JdbcTemplate control,db;
    String schema;
    UUID site=UUID.randomUUID(),browser=UUID.randomUUID(),local=UUID.randomUUID(),subject=UUID.randomUUID();
    UUID profile;
    InterestDao dao;
    IdentityDao identities;
    InterestService service;
    TransactionTemplate transaction;
    SignedSite signed;
    @BeforeEach void setup() throws Exception {
        String prefix="AD_PLATFORM";
        String url="jdbc:postgresql://"+System.getenv(prefix+"_DB_HOST")+":"+System.getenv(prefix+"_DB_PORT")+"/"+System.getenv(prefix+"_DB_NAME");
        String user=System.getenv(prefix+"_DB_USERNAME"),password=System.getenv(prefix+"_DB_PASSWORD");
        control=new JdbcTemplate(new DriverManagerDataSource(url,user,password));
        schema="claim_test_"+UUID.randomUUID().toString().replace("-","");control.execute("CREATE SCHEMA "+schema);
        var source=new DriverManagerDataSource(url+"?currentSchema="+schema,user,password);db=new JdbcTemplate(source);
        db.execute(Files.readString(Path.of("src/main/resources/schema.sql")));
        db.update("INSERT INTO accounts(id,username,password_hash,role) VALUES(1,'test','unused','ADVERTISER')");
        db.update("INSERT INTO members(id,account_id,member_name,website_name,website_url) VALUES(1,1,'test','test','https://shop.example')");
        db.update("UPDATE members SET review_status='APPROVED'");
        db.update("INSERT INTO site_credentials(member_id,site_id,api_key,secret_ciphertext,status) VALUES(1,?,'test','unused','ACTIVE')",site);
        identities=new IdentityDao(db);dao=new InterestDao(db);
        signed=new SignedSite(1L,site,"ADVERTISER","https://shop.example");
        profile=AccountContactService.accountProfile(signed,subject);
        identities.ensureProfile(browser);identities.ensureProfile(profile);
        identities.consent(site,local,true,1);identities.associate(site,local,browser);
        db.update("INSERT INTO registered_account_contacts(site_id,account_subject,channel,contact_key,profile_id) VALUES(?,?,'email','test',?)",site,subject,profile);
        service=new InterestService(dao,identities,null,new ObjectMapper(),null,2,30);
        transaction=new TransactionTemplate(new DataSourceTransactionManager(source));
    }
    @AfterEach void cleanup() {if(control!=null && schema!=null) control.execute("DROP SCHEMA "+schema+" CASCADE");}
    @Test void claimsOnlyPreloginHistoryOnceAndRetainsEventDeduplication() {
        var boundary=OffsetDateTime.now().minusMinutes(1);
        UUID event=UUID.randomUUID();
        var before=new BrowseEvent(site,1,"before",List.of("tag"),boundary.minusMinutes(1));
        dao.insert(event,browser,null,before);
        dao.insert(UUID.randomUUID(),browser,null,new BrowseEvent(site,2,"after",List.of(),boundary.plusSeconds(1)));
        transaction.executeWithoutResult(s->service.associate(signed,local,subject,1,boundary,profile));
        transaction.executeWithoutResult(s->service.associate(signed,local,subject,1,boundary,profile));
        assertEquals(1,dao.history(profile,boundary.minusDays(1)).size());
        assertEquals(2,dao.history(browser,boundary.minusDays(1)).size());
        assertFalse(dao.insert(event,browser,null,before));
        assertEquals(profile,dao.claimedProfile(browser,before.time()));
        assertNull(dao.claimedProfile(browser,boundary.plusSeconds(1)));
        transaction.executeWithoutResult(s->service.associate(signed,local,subject,1,boundary.plusSeconds(2),profile));
        assertEquals(2,dao.history(profile,boundary.minusDays(1)).size());
        assertEquals(2,dao.history(browser,boundary.minusDays(1)).size());
        UUID another=UUID.randomUUID();identities.ensureProfile(another);
        assertTrue(dao.claim(browser,another,site,UUID.randomUUID(),1,boundary));
        dao.attachAnonymous(browser,another);
        assertEquals(0,dao.history(another,boundary.minusDays(1)).size());
        db.update("UPDATE registered_account_contacts SET advertising_allowed=false");
        assertNull(dao.claimedProfile(browser,before.time()));
    }
    @Test void logoutDoesNotResetTheSharedBrowserProfile() {
        var identityService=new IdentityService(identities);
        identityService.setInterests(service);
        var before=OffsetDateTime.now().minusMinutes(1);
        dao.insert(UUID.randomUUID(),browser,null,new BrowseEvent(site,1,"before logout",List.of(),before));
        UUID ticket=transaction.execute(s->identityService.start(signed,local,UUID.randomUUID(),true));
        var redirect=transaction.execute(s->identityService.browser(ticket,browser));
        assertEquals(browser,redirect.visitor());
        assertEquals(redirect.visitor(),identities.resolve(site,local));
        assertEquals(browser,identities.resolveAt(site,local,before));
        assertEquals(1,dao.history(browser,before.minusDays(1)).size());
        assertEquals(1,dao.history(redirect.visitor(),before.minusDays(1)).size());
    }
    @Test void browserProofRepairsGuestContinuityWithoutMixingAccountEvents() {
        var identityService=new IdentityService(identities);identityService.setInterests(service);
        UUID current=UUID.randomUUID();identities.createVisitor(current);
        db.update("UPDATE platform_visitors SET created_at=now()-interval '5 minutes' WHERE id=?",browser);
        db.update("UPDATE platform_visitors SET created_at=now()-interval '2 minutes' WHERE id=?",current);
        var now=OffsetDateTime.now();
        dao.insert(UUID.randomUUID(),browser,null,new BrowseEvent(site,1,"before",List.of(),now.minusMinutes(3)));
        dao.insert(UUID.randomUUID(),browser,null,new BrowseEvent(site,2,"clothing",List.of(),now.minusMinutes(1)));
        dao.insert(UUID.randomUUID(),profile,profile,new BrowseEvent(site,3,"account",List.of(),now.minusMinutes(1)));
        UUID ticket=transaction.execute(s->identityService.start(signed,local,UUID.randomUUID(),false));
        transaction.executeWithoutResult(s->identityService.browser(ticket,current));
        assertEquals(current,identities.resolve(site,local));
        assertEquals("clothing",dao.history(current,now.minusDays(1)).getFirst().category());
        assertEquals(0,dao.history(browser,now.minusDays(1)).size());
        assertEquals(2,dao.history(current,now.minusDays(1)).size());
        assertEquals(1,dao.history(profile,now.minusDays(1)).size());
        assertFalse(identities.rotate(current,browser));
    }
    @Test void clearingAccountDoesNotEraseGuestHistoryAndCookieRefusalPreservesAssociatedAccountHistory() {
        var now=OffsetDateTime.now();
        dao.insert(UUID.randomUUID(),browser,null,new BrowseEvent(site,1,"guest",List.of(),now.minusMinutes(1)));
        transaction.executeWithoutResult(s->service.associate(signed,local,subject,1,now,profile));
        identities.clearAccount(profile);
        assertEquals(1,dao.history(browser,now.minusDays(1)).size());
        assertEquals(0,dao.history(profile,now.minusDays(1)).size());
        transaction.executeWithoutResult(s->service.associate(signed,local,subject,1,now,profile));
        transaction.executeWithoutResult(s->identities.revoke(site,local));
        assertEquals(0,dao.history(browser,now.minusDays(1)).size());
        assertEquals(1,dao.history(profile,now.minusDays(1)).size());
    }
}
