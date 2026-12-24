package com.ecommerce.controller;
import com.ecommerce.service.*;
import com.adecosystem.connection.SiteConnection.Credential;
import java.net.URI;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import static org.junit.jupiter.api.Assertions.*;
class PlatformConnectionControllerTest {
 boolean consent,active,stored,outage;
 final PlatformConnection connection=new PlatformConnection(null,URI.create("http://localhost:3001"),URI.create("http://localhost:3002"),URI.create("http://localhost:8082"),"ecommerce","test") {
   @Override public Credential credential() {return stored ? new Credential("key","secret") : null;}
 };
 final PlatformClient platform=new PlatformClient(null,"http://localhost:8082","","",connection) {
   @Override public boolean hasActiveAuthorization() {
     if(outage) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE);
     return active;
   }
 };
 final JdbcTemplate db=new JdbcTemplate() {
   @Override public <T> T queryForObject(String sql,Class<T> type) {return type.cast(consent);}
 };
 final PlatformConnectionController controller=new PlatformConnectionController(connection,platform,db);
 String status() {return controller.status(()->"ecommerce").getBody().toString();}
 @Test void missingCredentialWithConsentWaitsForSync() {consent=true;assertTrue(status().contains("SYNCING"));}
 @Test void missingRegistrationDoesNotRequestReconnect() {assertTrue(status().contains("REGISTRATION_REQUIRED"));}
 @Test void invalidCredentialRequiresReconnect() {consent=true;stored=true;assertTrue(status().contains("RECONNECT_REQUIRED"));}
 @Test void activeCredentialIsReady() {active=true;assertTrue(status().contains("CONNECTED"));}
 @Test void outageRemainsAnError() {outage=true;assertThrows(ResponseStatusException.class,()->status());}
}
