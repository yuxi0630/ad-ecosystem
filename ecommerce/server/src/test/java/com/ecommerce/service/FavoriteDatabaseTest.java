package com.ecommerce.service;

import com.ecommerce.dao.*;
import java.nio.file.*;
import java.util.*;
import org.junit.jupiter.api.*;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

@EnabledIfEnvironmentVariable(named="RUN_SECURITY_DB_TEST",matches="true")
class FavoriteDatabaseTest {
    String schema;
    JdbcTemplate control,db;
    FavoriteService service;
    PlatformClient platform=mock(PlatformClient.class);
    @BeforeEach void setup() throws Exception {
        String url="jdbc:postgresql://"+System.getenv("ECOMMERCE_DB_HOST")+":"+System.getenv("ECOMMERCE_DB_PORT")+"/"+System.getenv("ECOMMERCE_DB_NAME");
        String user=System.getenv("ECOMMERCE_DB_USERNAME"),password=System.getenv("ECOMMERCE_DB_PASSWORD");
        control=new JdbcTemplate(new DriverManagerDataSource(url,user,password));
        schema="favorite_test_"+UUID.randomUUID().toString().replace("-","");control.execute("CREATE SCHEMA "+schema);
        db=new JdbcTemplate(new DriverManagerDataSource(url+"?currentSchema="+schema,user,password));
        db.execute(Files.readString(Path.of("src/main/resources/schema.sql")));
        db.execute("TRUNCATE TABLE users CASCADE");
        db.update("INSERT INTO users(id,username,password_hash,nickname,role) VALUES(1,'alice','hash','Alice','CONSUMER'),(2,'bob','hash','Bob','CONSUMER'),(3,'seller','hash','Seller','MERCHANT')");
        db.update("INSERT INTO merchants(user_id) VALUES(3)");
        db.update("INSERT INTO products(id,merchant_id,name,price,category,description,image_url,status) VALUES(1,3,'Test',10,'运动','test','/image.jpg','ON_SHELF')");
        service=new FavoriteService(db,new UserDao(db),new ProductDao(db),platform);
    }
    @AfterEach void cleanup() {if(control!=null && schema!=null) control.execute("DROP SCHEMA "+schema+" CASCADE");}
    @Test void favoritesAreAccountOwnedIdempotentAndRemainRemovableAfterDelisting() {
        service.save("alice",1);var event=db.queryForObject("SELECT event_id FROM product_favorites",UUID.class);
        service.save("alice",1);assertEquals(1,service.list("alice").size());assertTrue(service.contains("alice",1));
        assertTrue(service.list("bob").isEmpty());service.remove("bob",1);assertTrue(service.contains("alice",1));
        service.remove("alice",1);assertFalse(service.contains("alice",1));service.save("alice",1);
        assertEquals(event,db.queryForObject("SELECT event_id FROM product_favorites",UUID.class));
        db.update("UPDATE products SET status='OFF_SHELF' WHERE id=1");assertEquals("OFF_SHELF",service.list("alice").getFirst().status());
        assertThrows(ResponseStatusException.class,()->service.save("bob",1));
        service.remove("alice",1);assertTrue(service.list("alice").isEmpty());
        assertThrows(ResponseStatusException.class,()->service.list("seller"));
    }
    @Test void unauthorizedFavoritesNeverReportAndLaterConsentDoesNotCollectPastActions() {
        db.update("UPDATE users SET advertising_allowed=false WHERE id=1");service.save("alice",1);service.flush();
        db.update("UPDATE users SET advertising_allowed=true,registration_contact_published=true,advertising_version=2 WHERE id=1");
        service.flush();verifyNoInteractions(platform);
    }
    @Test void authorizedFavoriteReportsOnceWithHigherWeightTypeAndStopsAfterRevocation() {
        db.update("UPDATE users SET advertising_allowed=true,registration_contact_published=true,advertising_version=2 WHERE id IN(1,2)");
        service.save("alice",1);service.flush();service.save("alice",1);service.flush();
        verify(platform,times(1)).call(eq("POST"),eq("/api/site/events/favorite"),argThat(value->value instanceof FavoriteService.Event event && event.active() && event.stateVersion()==1 && event.accountConsentVersion()==2 && event.accountSubject()!=null));
        service.save("bob",1);db.update("UPDATE users SET advertising_allowed=false,advertising_version=3 WHERE id=2");service.flush();
        verifyNoMoreInteractions(platform);
    }

    @Test void cancellationAndReactivationUseNewVersionsWithoutDuplicatingTheFavorite() {
        db.update("UPDATE users SET advertising_allowed=true,registration_contact_published=true,advertising_version=2 WHERE id=1");
        service.save("alice",1);service.flush();service.remove("alice",1);service.flush();service.remove("alice",1);service.flush();
        service.save("alice",1);service.flush();
        var sent=org.mockito.ArgumentCaptor.forClass(Object.class);
        verify(platform,times(3)).call(eq("POST"),eq("/api/site/events/favorite"),sent.capture());
        var events=sent.getAllValues().stream().map(value->(FavoriteService.Event)value).toList();
        assertEquals(List.of(1L,2L,3L),events.stream().map(FavoriteService.Event::stateVersion).toList());
        assertEquals(List.of(true,false,true),events.stream().map(FavoriteService.Event::active).toList());
        assertEquals(events.get(0).eventId(),events.get(2).eventId());
        assertEquals(1,db.queryForObject("SELECT count(*) FROM product_favorites",Integer.class));
    }

    @Test void failedCancellationRetriesAndCannotBeLostByUnauthorizedResaving() {
        db.update("UPDATE users SET advertising_allowed=true,registration_contact_published=true,advertising_version=2 WHERE id=1");
        service.save("alice",1);service.flush();clearInvocations(platform);
        service.remove("alice",1);
        doThrow(new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE)).when(platform).call(anyString(),anyString(),any());
        service.flush();assertEquals(1,db.queryForObject("SELECT reported_version FROM product_favorites",Long.class));
        reset(platform);db.update("UPDATE product_favorites SET next_attempt_at=now()-interval '1 second'");service.flush();
        verify(platform).call(eq("POST"),eq("/api/site/events/favorite"),argThat(value->value instanceof FavoriteService.Event event && !event.active() && event.stateVersion()==2));
        db.update("UPDATE users SET advertising_allowed=false,advertising_version=3 WHERE id=1");
        service.save("alice",1);service.flush();
        assertTrue(service.contains("alice",1));
        verify(platform).call(eq("POST"),eq("/api/site/events/favorite"),argThat(value->value instanceof FavoriteService.Event event && !event.active() && event.stateVersion()==3));
    }
}
