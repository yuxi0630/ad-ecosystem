package com.socialmedia.service;

import com.socialmedia.dao.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdEventServiceTest {
    final AdEventDao events=mock(AdEventDao.class);
    final AdReceiptDao receipts=mock(AdReceiptDao.class);
    final PlatformClient platform=mock(PlatformClient.class);
    final AdEventService service=new AdEventService(events,receipts,platform);
    final UUID viewer=UUID.randomUUID(),event=UUID.randomUUID(),delivery=UUID.randomUUID();
    final OffsetDateTime time=OffsetDateTime.now();
    AdEventServiceTest() { when(platform.configured()).thenReturn(true); }

    @Test void durableAcceptanceDoesNotDependOnPlatformAvailability() {
        when(receipts.owns(delivery,viewer)).thenReturn(true);
        when(events.enqueue(viewer,"click",event,delivery,time)).thenReturn(true);
        assertEquals("ACCEPTED",service.accept(viewer,"click",event,delivery,time).get("result"));
        verifyNoInteractions(platform);
    }

    @Test void cannotSubmitEventsForAnotherViewer() {
        assertThrows(ResponseStatusException.class,()->service.accept(viewer,"click",event,delivery,time));
        verifyNoInteractions(events,platform);
    }

    @Test void retryUsesTheOriginalEventAfterAnUncertainResponse() {
        when(events.pending()).thenReturn(List.of(event));
        when(events.claim(event)).thenReturn(new AdEventDao.Pending(event,delivery,"click",time));
        when(platform.call(eq("POST"),eq("/api/site/events/click"),any()))
            .thenThrow(new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE)).thenReturn(null);
        service.flush();
        verify(events).retry(event);
        verify(events,never()).complete(any(),anyBoolean());
        service.flush();
        verify(events).complete(event,true);
        verify(platform,times(2)).call("POST","/api/site/events/click",Map.of("eventId",event,"deliveryId",delivery,"timestamp",time));
    }

    @Test void permanentRejectionDoesNotRetryForever() {
        when(events.pending()).thenReturn(List.of(event));
        when(events.claim(event)).thenReturn(new AdEventDao.Pending(event,delivery,"click",time));
        when(platform.call(any(),any(),any())).thenThrow(new ResponseStatusException(HttpStatus.NOT_FOUND));
        service.flush();
        verify(events).complete(event,false);
        verify(events,never()).retry(any());
    }
}
