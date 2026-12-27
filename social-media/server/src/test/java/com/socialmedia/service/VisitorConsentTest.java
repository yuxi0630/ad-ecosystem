package com.socialmedia.service;

import com.socialmedia.dao.VisitorDao;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class VisitorConsentTest {
    final VisitorDao dao = mock(VisitorDao.class);
    final PlatformClient platform = mock(PlatformClient.class);
    final VisitorService service = new VisitorService(dao,platform,java.net.URI.create("https://ads.example"));
    final UUID visitor = UUID.randomUUID();
    VisitorConsentTest() { when(platform.configured()).thenReturn(true); }

    @Test void grantedAccountConsentDoesNotRequireCookieSync() {
        when(dao.get(visitor)).thenReturn(new VisitorDao.Choice("granted",false,false,false,1,1,null));
        assertEquals(visitor,service.consented(visitor));
        assertNull(service.personalized(visitor));
        verifyNoInteractions(platform);
    }

    @Test void unpublishedGrantCannotBeUsedForPersonalization() {
        when(dao.get(visitor)).thenReturn(new VisitorDao.Choice("granted",true,false,false,1,0,null));
        assertNull(service.consented(visitor));
        assertNull(service.personalized(visitor));
    }

    @Test void failedWithdrawalRemainsDisabledAndCannotBeOvertakenByRegrant() {
        when(dao.get(visitor)).thenReturn(new VisitorDao.Choice("denied",false,true,false,2,1,null));
        when(platform.call(anyString(),anyString(),any())).thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE));
        assertNull(service.consented(visitor));
        assertThrows(ResponseStatusException.class,()->service.choose(visitor,"granted",null));
        verify(dao,never()).reported(any(),anyLong());
    }

    @Test void completedWithdrawalDoesNotClearNewerLocalState() {
        when(dao.pending()).thenReturn(List.of(new VisitorDao.Update(visitor,"denied",2,null)));
        service.flushConsentUpdates();
        verify(dao).reported(visitor,2);
    }
    @Test void unconnectedSiteWaitsWithoutAttemptingPlatformCalls() {
        when(platform.configured()).thenReturn(false);
        service.flushConsentUpdates();
        verifyNoInteractions(dao);
        verify(platform,never()).call(any(),any(),any());
    }

    @Test void previouslyQueuedChoiceIsSentWhenSiteConnects() {
        when(platform.configured()).thenReturn(false);
        service.flushConsentUpdates();
        verify(dao,never()).reported(any(),anyLong());
        when(platform.configured()).thenReturn(true);
        when(dao.pending()).thenReturn(List.of(new VisitorDao.Update(visitor,"granted",1,null)));
        service.flushConsentUpdates();
        verify(dao).reported(visitor,1);
    }
}
