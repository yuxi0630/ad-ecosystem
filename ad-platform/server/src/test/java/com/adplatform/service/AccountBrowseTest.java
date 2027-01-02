package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.model.*;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AccountBrowseTest {
    final IdentityDao identities = mock(IdentityDao.class);
    final InterestDao events = mock(InterestDao.class);
    final ProductCatalogDao ads = mock(ProductCatalogDao.class);
    final InterestService service = new InterestService(events,identities,ads,new tools.jackson.databind.ObjectMapper(),null,2,30);
    final UUID site = UUID.randomUUID(), local = UUID.randomUUID(), account = UUID.randomUUID(), event = UUID.randomUUID();
    final SignedSite shop = new SignedSite(1,site,"ADVERTISER","https://shop.example");
    final OffsetDateTime now = OffsetDateTime.now();

    @Test void loggedInBrowseIsStoredWithoutCookieSync() {
        UUID profile = AccountContactService.accountProfile(shop,account);
        when(identities.lockAccountConsented(site,account,1)).thenReturn(true);
        when(identities.lockAuthorized(profile)).thenReturn(true);
        var product = mock(com.adplatform.dto.ProductRequests.CatalogProduct.class);
        when(product.promotable()).thenReturn(true);
        when(product.category()).thenReturn("科技");
        when(product.tags()).thenReturn(List.of("耳机"));
        when(ads.product(site,1)).thenReturn(product);
        service.record(shop,event,local,1,now,account,0,1);
        verify(events).insert(eq(event),eq(profile),eq(profile),any());
    }

    @Test void oldAccountConsentVersionCannotReplayBrowseAfterWithdrawal() {
        assertThrows(ResponseStatusException.class,()->service.record(shop,event,local,1,now,account,0,1));
        verifyNoInteractions(events,ads);
    }

    @Test void anonymousBrowseStillNeedsCookieMapping() {
        when(identities.lockConsented(site,local,3)).thenReturn(true);
        assertThrows(ResponseStatusException.class,()->service.record(shop,event,local,1,now,null,3,0));
        verifyNoInteractions(events);
    }

    @Test void loggedInBrowseUpdatesOnlyAccountEvenWithValidCookie() {
        UUID profile = AccountContactService.accountProfile(shop,account);
        when(identities.lockAccountConsented(site,account,1)).thenReturn(true);
        when(identities.lockAuthorized(profile)).thenReturn(true);
        var product = mock(com.adplatform.dto.ProductRequests.CatalogProduct.class);
        when(product.promotable()).thenReturn(true);
        when(product.category()).thenReturn("科技");
        when(product.tags()).thenReturn(List.of("耳机"));
        when(ads.product(site,1)).thenReturn(product);
        when(events.insert(eq(event),eq(profile),eq(profile),any())).thenReturn(true);
        when(events.history(eq(profile),any())).thenReturn(List.of(new BrowseEvent(site,1,"科技",List.of("耳机"),now)));
        service.record(shop,event,local,1,now,account,3,1);
        verify(identities,never()).lockConsented(any(),any(),anyLong());
        verify(identities,never()).resolve(any(),any());
        verify(events).save(eq(profile),anyString(),anyString());
        verify(events,times(1)).save(any(),anyString(),anyString());
    }

    @Test void invalidAccountCannotFallBackToAnonymousCollection() {
        assertThrows(ResponseStatusException.class,()->service.record(shop,event,local,1,now,account,3,1));
        verify(identities,never()).lockConsented(any(),any(),anyLong());
        verifyNoInteractions(events,ads);
    }

    @Test void anonymousBrowseUpdatesOnlyMappedBrowser() {
        UUID browser = UUID.randomUUID();
        when(identities.lockConsented(site,local,3)).thenReturn(true);
        when(identities.resolveAt(eq(site),eq(local),any())).thenReturn(browser);
        when(identities.lockAuthorized(browser)).thenReturn(true);
        var product = mock(com.adplatform.dto.ProductRequests.CatalogProduct.class);
        when(product.promotable()).thenReturn(true);
        when(product.category()).thenReturn("科技");
        when(product.tags()).thenReturn(List.of("耳机"));
        when(ads.product(site,1)).thenReturn(product);
        when(events.insert(eq(event),eq(browser),isNull(),any())).thenReturn(true);
        when(events.history(eq(browser),any())).thenReturn(List.of(new BrowseEvent(site,1,"科技",List.of("耳机"),now)));
        service.record(shop,event,local,1,now,null,3,0);
        verify(events).save(eq(browser),anyString(),anyString());
        verify(identities,never()).ensureProfile(any());
    }
}
