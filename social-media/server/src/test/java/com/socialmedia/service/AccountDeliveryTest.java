package com.socialmedia.service;
import com.socialmedia.dao.*;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
class AccountDeliveryTest {
    @Test void accountIdentityIsForwardedEvenWhenOptionalCookiesAreRejected() {
        var platform=mock(PlatformClient.class);
        when(platform.configured()).thenReturn(true);
        var visitors=mock(VisitorService.class);
        var users=mock(SocialDao.class);
        UUID account=UUID.randomUUID(),site=UUID.randomUUID();
        when(users.advertisingAuthorizationForTarget(eq("reader"),any())).thenReturn(new SocialDao.AdAuthorization(true,1,false));
        when(users.advertisingSubject("reader")).thenReturn(account);
        var db=mock(org.springframework.jdbc.core.JdbcTemplate.class);
        when(db.queryForObject(anyString(),eq(Boolean.class),eq("feed"))).thenReturn(true);
        var service=new MediaAdService(platform,visitors,mock(AdReceiptDao.class),mock(AdEventService.class),users,db);
        service.request(UUID.randomUUID(),null,"reader",site,"feed",1L,"",List.of());
        var payload=ArgumentCaptor.forClass(Object.class);
        verify(platform).call(eq("POST"),eq("/api/site/ads/request"),payload.capture());
        var body=(Map<?,?>)payload.getValue();
        assertEquals(account,body.get("accountSubject"));
        assertEquals(1L,body.get("adSlotId"));
        assertFalse(body.containsKey("visitorId"));
    }
}
