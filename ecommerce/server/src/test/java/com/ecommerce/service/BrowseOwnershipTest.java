package com.ecommerce.service;

import com.ecommerce.dao.*;
import com.ecommerce.model.Product;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class BrowseOwnershipTest {
    final BrowseDao dao=mock(BrowseDao.class);
    final VisitorService visitors=mock(VisitorService.class);
    final ProductDao products=mock(ProductDao.class);
    final PlatformClient platform=mock(PlatformClient.class);
    final UserDao users=mock(UserDao.class);
    final BrowseService service=new BrowseService(dao,visitors,products,platform,users);
    final UUID visitor=UUID.randomUUID(),account=UUID.randomUUID(),event=UUID.randomUUID();

    BrowseOwnershipTest() { when(products.visible(1)).thenReturn(mock(Product.class)); }

    @Test void loggedInButUnpublishedAccountDoesNotCollectAsAnonymous() {
        when(users.advertisingAuthorization("reader")).thenReturn(new UserDao.AdAuthorization(true,1,true));
        service.collect(visitor,1,event,OffsetDateTime.now(),"reader",1,0);
        verifyNoInteractions(visitors,dao,platform);
    }

    @Test void loggedInUnauthorizedAccountDoesNotCollectAsAnonymous() {
        when(users.advertisingAuthorization("reader")).thenReturn(new UserDao.AdAuthorization(false,1,false));
        service.collect(visitor,1,event,OffsetDateTime.now(),"reader",1,0);
        verifyNoInteractions(visitors,dao,platform);
    }

    @Test void authorizedLoginQueuesOnlyAccountEventWithoutCookieCheck() {
        when(users.advertisingAuthorization("reader")).thenReturn(new UserDao.AdAuthorization(true,1,false));
        when(users.advertisingSubject("reader")).thenReturn(account);
        service.collect(visitor,1,event,OffsetDateTime.now(),"reader",0,1);
        verify(dao).add(argThat(pending -> account.equals(pending.accountSubject()) && pending.accountConsentVersion()==1));
        verifyNoInteractions(visitors);
    }

    @Test void anonymousCollectionRequiresCurrentCookieConsent() {
        when(users.advertisingAuthorization(null)).thenReturn(new UserDao.AdAuthorization(false,0,false));
        when(visitors.personalized(visitor)).thenReturn(visitor);
        when(visitors.version(visitor)).thenReturn(2L);
        service.collect(visitor,1,event,OffsetDateTime.now(),null,1,0);
        verifyNoInteractions(dao,platform);
        service.collect(visitor,1,event,OffsetDateTime.now(),null,2,0);
        verify(dao).add(argThat(pending -> pending.accountSubject()==null && pending.consentVersion()==2));
    }
}
