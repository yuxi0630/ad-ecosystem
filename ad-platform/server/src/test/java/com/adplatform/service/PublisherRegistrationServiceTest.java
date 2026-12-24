package com.adplatform.service;

import com.adplatform.dao.AccountDao;
import com.adplatform.dto.Requests.*;
import java.net.URI;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class PublisherRegistrationServiceTest {
    static class Database extends JdbcTemplate {
        int writes;
        @Override public <T> T queryForObject(String sql,Class<T> type,Object... args) {return type.cast(false);}
        @Override public int update(String sql,Object... args) {
            assertTrue(sql.contains("publisher_registration_requests"));
            assertEquals("encoded-password",args[2]);
            writes++;return 1;
        }
    }
    final Database db=new Database();
    final AccountDao accounts=new AccountDao(null) {
        @Override public com.adplatform.model.Account account(String name) {return null;}
        @Override public long createAccount(String name,String hash,String role) {fail("Registration requires administrator consent first");return 0;}
    };
    final PasswordEncoder encoder=new PasswordEncoder() {
        public String encode(CharSequence raw) {return "encoded-password";}
        public boolean matches(CharSequence raw,String hash) {return false;}
    };
    final PublisherRegistrationService service=new PublisherRegistrationService(db,accounts,null,encoder,null,
        "http://localhost:3003",URI.create("http://127.0.0.1:8083"),"http://localhost:3004",URI.create("http://127.0.0.1:8084"),"http://localhost:3001",URI.create("http://127.0.0.1:8081"));

    Registration registration(String url) {return new Registration("publisher-test","123456","PUBLISHER",new Application("新闻",url));}

    @Test void registrationRedirectsToConsentWithoutCreatingAccount() {
        var result=service.start(registration("http://localhost:3003/"),new MockHttpSession());
        assertTrue(result.get("authorizationUrl").startsWith("http://localhost:3003/publisher-authorization?request="));
        assertEquals(1,db.writes);
    }
    @Test void advertiserRequiresShopConsentWithoutCreatingAccount() {
        var input=new Registration("advertiser-test","123456","ADVERTISER",new Application("商城","http://localhost:3001"));
        assertTrue(service.start(input,new MockHttpSession()).get("authorizationUrl").startsWith("http://localhost:3001/publisher-authorization?request="));
        assertEquals(1,db.writes);
    }
    @Test void advertiserCannotUseMediaConsent() {
        var input=new Registration("advertiser-test","123456","ADVERTISER",new Application("新闻","http://localhost:3003"));
        assertThrows(ResponseStatusException.class,()->service.start(input,new MockHttpSession()));
        assertEquals(0,db.writes);
    }
    @Test void publisherCannotUseShopConsent() {
        assertThrows(ResponseStatusException.class,()->service.start(registration("http://localhost:3001"),new MockHttpSession()));
        assertEquals(0,db.writes);
    }
    @Test void arbitraryUrlCannotSelectVerificationBackend() {
        assertThrows(ResponseStatusException.class,()->service.start(registration("https://untrusted.example/"),new MockHttpSession()));
        assertEquals(0,db.writes);
    }
    @Test void callbackFromAnotherBrowserIsRejectedBeforeRedeemingCode() {
        assertThrows(ResponseStatusException.class,()->service.complete(UUID.randomUUID(),UUID.randomUUID(),new MockHttpSession()));
        assertEquals(0,db.writes);
    }
}
