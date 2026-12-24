package com.adecosystem.connection;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockHttpSession;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class MediaConnectionAccessTest {
    static class Database extends JdbcTemplate {
        int calls;
        @Override public <T> T queryForObject(String sql,Class<T> type,Object... args) {
            calls++;
            assertTrue(sql.contains("u.login_enabled"));
            return type.cast("owner".equals(args[0]));
        }
    }
    final Database db=new Database();
    final MediaConnectionAccess access=new MediaConnectionAccess(db);
    @Test void anonymousCannotManageConnection() {
        assertEquals(401,assertThrows(ResponseStatusException.class,()->access.requireAdministrator(null)).getStatusCode().value());
        assertEquals(0,db.calls);
    }
    @Test void ordinaryRegisteredUserCannotManageConnection() {
        assertEquals(403,assertThrows(ResponseStatusException.class,()->access.requireAdministrator(()->"reader")).getStatusCode().value());
    }
    @Test void provisionedAdministratorCanManageConnection() {
        assertDoesNotThrow(()->access.requireAdministrator(()->"owner"));
    }
    @Test void callbackMustBeCompletedByInitiatingAdministrator() {
        var controller=new MediaConnectionController(null,access);
        assertThrows(ResponseStatusException.class,()->controller.callback(new MockHttpSession(),()->"owner",UUID.randomUUID(),"state"));
    }
    @Test void anonymousCannotApproveRegistration() {
        var service=new MediaRegistrationAuthorization(db,null,null,access);
        assertEquals(401,assertThrows(ResponseStatusException.class,()->service.decide(UUID.randomUUID(),true,null)).getStatusCode().value());
    }
    @Test void ordinaryUserCannotApproveRegistration() {
        var service=new MediaRegistrationAuthorization(db,null,null,access);
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.decide(UUID.randomUUID(),true,()->"reader")).getStatusCode().value());
    }
}
