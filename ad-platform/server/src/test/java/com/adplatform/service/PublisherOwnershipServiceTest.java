package com.adplatform.service;
import com.adplatform.model.Member;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class PublisherOwnershipServiceTest {
    static class Database extends JdbcTemplate {
        boolean allowed;
        int calls;
        @Override public <T> T queryForObject(String sql, Class<T> type, Object... args) {
            calls++;
            assertEquals("http://localhost:3003", args[0]);
            assertEquals(7L, args[1]);
            return type.cast(allowed);
        }
    }
    final Database db = new Database();
    final PublisherOwnershipService service = new PublisherOwnershipService(db);
    Member member(String type) {
        return new Member(7,8,"site",type,"news","http://localhost:3003/","APPROVED","ACTIVE",null,null,null,null,null);
    }
    @Test void approvalAloneDoesNotProveOwnership() {
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.requireOwner(member("PUBLISHER"))).getStatusCode().value());
    }
    @Test void verifiedBindingAllowsItsMemberAndOrigin() {
        db.allowed=true;
        assertDoesNotThrow(()->service.requireOwner(member("PUBLISHER")));
        assertEquals(1,db.calls);
    }
    @Test void advertiserFlowDoesNotRequirePublisherBinding() {
        service.requireOwner(member("ADVERTISER"));
        assertEquals(0,db.calls);
    }
    @Test void normalizesOriginAndRejectsCredentialsInUrl() {
        assertEquals("https://example.com",PublisherOwnershipService.origin("HTTPS://Example.COM:443/news"));
        assertEquals("http://localhost:3003",PublisherOwnershipService.origin("http://localhost:3003/"));
        assertThrows(ResponseStatusException.class,()->PublisherOwnershipService.origin("https://user@example.com"));
        assertThrows(ResponseStatusException.class,()->PublisherOwnershipService.origin("file:///tmp/site"));
    }
}
