package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.dto.ProductRequests.CatalogProduct;
import com.adplatform.model.SignedSite;
import java.nio.file.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.*;
import org.springframework.transaction.support.TransactionTemplate;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@EnabledIfEnvironmentVariable(named="RUN_INTEREST_DB_TEST",matches="true")
class FavoriteInterestDatabaseTest {
    @Test void favoritePersistsOnceAndContributesThreeTimesAsMuchToTheAccountProfile() throws Exception {
        String url="jdbc:postgresql://"+System.getenv("AD_PLATFORM_DB_HOST")+":"+System.getenv("AD_PLATFORM_DB_PORT")+"/"+System.getenv("AD_PLATFORM_DB_NAME");
        String user=System.getenv("AD_PLATFORM_DB_USERNAME"),password=System.getenv("AD_PLATFORM_DB_PASSWORD");
        var control=new JdbcTemplate(new DriverManagerDataSource(url,user,password));
        String schema="favorite_interest_"+UUID.randomUUID().toString().replace("-","");control.execute("CREATE SCHEMA "+schema);
        try {
            var source=new DriverManagerDataSource(url+"?currentSchema="+schema,user,password);var db=new JdbcTemplate(source);
            db.execute(Files.readString(Path.of("src/main/resources/schema.sql")));
            UUID site=UUID.randomUUID(),account=UUID.randomUUID(),browser=UUID.randomUUID();
            var shop=new SignedSite(1,site,"ADVERTISER","https://shop.example");
            UUID profile=AccountContactService.accountProfile(shop,account);
            db.update("INSERT INTO accounts(id,username,password_hash,role) VALUES(1,'test','unused','ADVERTISER')");
            db.update("INSERT INTO members(id,account_id,member_name,member_type,website_name,website_url) VALUES(1,1,'test','ADVERTISER','test','https://shop.example')");
            db.update("INSERT INTO site_credentials(member_id,site_id,api_key,secret_ciphertext,status) VALUES(1,?,'test','unused','ACTIVE')",site);
            db.update("INSERT INTO platform_visitors(id) VALUES(?)",profile);
            var identity=mock(IdentityDao.class);when(identity.lockAccountConsented(site,account,1)).thenReturn(true);when(identity.lockAuthorized(profile)).thenReturn(true);
            var catalog=new ProductCatalogDao(db);var now=OffsetDateTime.now();
            catalog.catalog(site,new CatalogProduct(1,"browse",List.of("browse"),"https://shop.example/products/1",true,now,"browse","test","https://shop.example/1.jpg"));
            catalog.catalog(site,new CatalogProduct(2,"favorite",List.of("favorite"),"https://shop.example/products/2",true,now,"favorite","test","https://shop.example/2.jpg"));
            var dao=new InterestDao(db);var service=new InterestService(dao,identity,catalog,new ObjectMapper(),null,2,30);
            var transaction=new TransactionTemplate(new DataSourceTransactionManager(source));UUID favoriteEvent=UUID.randomUUID();
            transaction.executeWithoutResult(status->{
                service.record(shop,UUID.randomUUID(),browser,1,now,account,0,1);
                service.record(shop,favoriteEvent,browser,2,now,account,0,1,"FAVORITE");
                service.record(shop,favoriteEvent,browser,2,now,account,0,1,"FAVORITE");
                service.record(shop,UUID.randomUUID(),browser,2,now,account,0,1,"FAVORITE");
            });
            assertEquals(2,dao.history(profile,now.minusDays(30)).size());assertTrue(dao.history(browser,now.minusDays(30)).isEmpty());
            assertEquals(1,db.queryForObject("SELECT count(*) FROM browse_events WHERE event_type='FAVORITE'",Integer.class));
            var weights=service.profile(profile,now).weights();assertEquals(.75,weights.categories().get("favorite"),1e-12);assertEquals(.25,weights.categories().get("browse"),1e-12);
            assertEquals(.75,weights.tags().get("favorite"),1e-12);
            transaction.executeWithoutResult(status->service.favorite(shop,favoriteEvent,account,2,now,1,2,false));
            var cancelled=service.profile(profile,now);
            assertEquals(2,cancelled.history().size());
            assertTrue(cancelled.history().stream().anyMatch(event->event.eventType().equals("FAVORITE") && !event.active()));
            assertEquals(Map.of("browse",1.0),cancelled.weights().categories());
            assertTrue(db.queryForObject("SELECT categories::text FROM user_interest_profiles WHERE visitor_id=?",String.class,profile).contains("browse"));
            transaction.executeWithoutResult(status->{
                service.favorite(shop,favoriteEvent,account,2,now,1,1,true);
                service.record(shop,favoriteEvent,browser,2,now,account,0,1,"FAVORITE");
            });
            assertEquals(Map.of("browse",1.0),service.profile(profile,now).weights().categories());
            transaction.executeWithoutResult(status->service.favorite(shop,favoriteEvent,account,2,now,1,3,true));
            assertEquals(.75,service.profile(profile,now).weights().categories().get("favorite"),1e-12);
            transaction.executeWithoutResult(status->service.favorite(shop,favoriteEvent,account,2,now,1,2,false));
            assertEquals(.75,service.profile(profile,now).weights().categories().get("favorite"),1e-12);
            assertEquals(2,dao.history(profile,now.minusDays(30)).size());
            verify(identity,never()).resolve(any(),any());verify(identity,never()).lockConsented(any(),any(),anyLong());
            assertThrows(ResponseStatusException.class,()->service.record(shop,UUID.randomUUID(),browser,2,now,null,0,0,"FAVORITE"));
            when(identity.lockAccountConsented(site,account,1)).thenReturn(false);
            assertThrows(ResponseStatusException.class,()->service.record(shop,UUID.randomUUID(),browser,2,now,account,0,1,"FAVORITE"));
            transaction.executeWithoutResult(status->service.favorite(shop,favoriteEvent,account,2,now,1,4,false));
            assertEquals(Map.of("browse",1.0),service.profile(profile,now).weights().categories());
        } finally {control.execute("DROP SCHEMA "+schema+" CASCADE");}
    }
}
