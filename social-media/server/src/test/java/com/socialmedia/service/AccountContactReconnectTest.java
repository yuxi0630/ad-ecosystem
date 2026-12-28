package com.socialmedia.service;

import com.socialmedia.dao.SocialDao;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.mockito.Mockito.*;
import static org.mockito.ArgumentMatchers.*;

class AccountContactReconnectTest {
    @Test void publicationTargetsNewCredentialAndRejectsInFlightCredentialChanges() {
        var users=mock(SocialDao.class);
        var platform=mock(PlatformClient.class);
        var service=new AccountContactPublisher(users,platform);
        var contact=new SocialDao.PendingContact(UUID.randomUUID(),"email","reader@example.test",true,1);
        when(platform.configured()).thenReturn(true);
        when(platform.contactPublicationTarget()).thenReturn("old","old","new");
        when(users.pendingContactForTarget("reader","old")).thenReturn(contact);
        service.publishFor("reader");
        verify(users,never()).markContactPublishedToTarget(any(),anyLong(),anyString());
        when(platform.contactPublicationTarget()).thenReturn("new");
        when(users.pendingContactForTarget("reader","new")).thenReturn(contact);
        service.publishFor("reader");
        verify(users).markContactPublishedToTarget(contact.subject(),1,"new");
    }
}
