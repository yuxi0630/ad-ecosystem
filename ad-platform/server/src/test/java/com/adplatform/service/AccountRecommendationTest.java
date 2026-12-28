package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.model.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

class AccountRecommendationTest {
    final UUID site = UUID.randomUUID(), local = UUID.randomUUID(), account = UUID.randomUUID(), profile = UUID.randomUUID();
    final SignedSite publisher = new SignedSite(1, site, "PUBLISHER", "https://news.example");
    final DeliveryDao ads = mock(DeliveryDao.class);
    final IdentityDao identities = mock(IdentityDao.class);
    final AccountContactDao contacts = mock(AccountContactDao.class);
    final InterestService interests = mock(InterestService.class);
    final RecommendationService service = new RecommendationService(ads, identities, contacts, interests,
        .2,.4,.4,.2,new BigDecimal("0.70")) {
        @Override protected DeliveryDao.Candidate randomAd(List<DeliveryDao.Candidate> available) { return available.getLast(); }
    };

    AccountRecommendationTest() {
        when(ads.slot(site,"feed")).thenReturn(new AdSlot(1,site,"feed","广告","feed","600×300","ACTIVE"));
        when(ads.eligible(any(),any())).thenReturn(List.of(candidate(1),candidate(2)));
        when(contacts.linkedProfile(site,account)).thenReturn(profile);
        when(interests.profile(any(),any())).thenAnswer(call -> {
            var history = profile.equals(call.getArgument(0))
                ? List.of(new BrowseEvent(site,1,"科技",List.of(),OffsetDateTime.now())) : List.<BrowseEvent>of();
            return new InterestService.Profile(history,new InterestService.Weights(Map.of(),Map.of()));
        });
        when(interests.browseWeight(any(),any())).thenReturn(1.0);
    }

    DeliveryDao.Candidate candidate(long id) {
        return new DeliveryDao.Candidate(id,site,id,"广告","介绍","/image.jpg","https://shop.example/item",
            "科技",Set.of(),"CPM",BigDecimal.ONE,0,0);
    }

    @Test void accountHistoryWorksWithoutCookieMapping() {
        when(identities.lockConsented(site,local)).thenReturn(true);
        assertEquals(1,service.request(publisher,"feed","",local,account,Set.of()).adId());
        verify(contacts).linkedProfile(site,account);
        verify(interests).profile(eq(profile),any());
        verify(ads).delivered(any(),any(),any(),eq(profile),any());
    }

    @Test void refusingCookieDoesNotDisableAuthorizedAccountHistory() {
        assertEquals(1,service.request(publisher,"feed","",local,account,Set.of()).adId());
        verify(contacts).linkedProfile(site,account);
        verify(identities,never()).resolve(any(),any());
    }

    @Test void authorizedAccountDoesNotRequireAnyCookieIdentifier() {
        assertEquals(1,service.request(publisher,"feed","",null,account,Set.of()).adId());
        verify(contacts).linkedProfile(site,account);
    }

    @Test void missingOrUnauthorizedAccountUsesNonPersonalizedInventory() {
        when(contacts.linkedProfile(site,account)).thenReturn(null);
        assertEquals(2,service.request(publisher,"feed","",null,account,Set.of()).adId());
    }

    @Test void emptyAccountHistoryFallsBackToBrowserHistory() {
        UUID browser = UUID.randomUUID();
        when(identities.lockConsented(site,local)).thenReturn(true);
        when(identities.resolve(site,local)).thenReturn(browser);
        when(interests.profile(eq(profile),any())).thenReturn(new InterestService.Profile(List.of(),new InterestService.Weights(Map.of(),Map.of())));
        when(interests.profile(eq(browser),any())).thenReturn(browserProfile());
        assertEquals(1,service.request(publisher,"feed","",local,account,Set.of()).adId());
        verify(interests).profile(eq(browser),any());
        verify(ads).delivered(any(),any(),any(),eq(browser),any());
    }

    InterestService.Profile browserProfile() {
        return new InterestService.Profile(List.of(new BrowseEvent(site,1,"科技",List.of(),OffsetDateTime.now())),
            new InterestService.Weights(Map.of(),Map.of()));
    }

    @Test void cancelledFavoritesDoNotOverrideValidBrowserInterests() {
        UUID browser=UUID.randomUUID();
        when(identities.lockConsented(site,local)).thenReturn(true);
        when(identities.resolve(site,local)).thenReturn(browser);
        var cancelled=new BrowseEvent(site,1,"科技",List.of(),OffsetDateTime.now(),"FAVORITE",false);
        when(interests.profile(eq(profile),any())).thenReturn(new InterestService.Profile(List.of(cancelled),new InterestService.Weights(Map.of(),Map.of())));
        var browse=new BrowseEvent(site,2,"科技",List.of(),OffsetDateTime.now());
        when(interests.profile(eq(browser),any())).thenReturn(new InterestService.Profile(List.of(browse),new InterestService.Weights(Map.of(),Map.of())));
        assertEquals(2,service.request(publisher,"feed","",local,account,Set.of()).adId());
        verify(ads).delivered(any(),any(),any(),eq(browser),any());
    }

    @Test void unmatchedAccountUsesValidBrowserWithoutMerging() {
        UUID browser = UUID.randomUUID();
        when(contacts.linkedProfile(site,account)).thenReturn(null);
        when(identities.lockConsented(site,local)).thenReturn(true);
        when(identities.resolve(site,local)).thenReturn(browser);
        when(interests.profile(eq(browser),any())).thenReturn(browserProfile());
        assertEquals(1,service.request(publisher,"feed","",local,account,Set.of()).adId());
        verify(ads).delivered(any(),any(),any(),eq(browser),any());
        verify(interests,never()).rebuild(any());
        verify(interests,never()).clear(any());
    }

    @Test void anonymousMediaUsesValidBrowser() {
        UUID browser = UUID.randomUUID();
        when(identities.lockConsented(site,local)).thenReturn(true);
        when(identities.resolve(site,local)).thenReturn(browser);
        when(interests.profile(eq(browser),any())).thenReturn(browserProfile());
        assertEquals(1,service.request(publisher,"feed","",local,null,Set.of()).adId());
        verifyNoInteractions(contacts);
        verify(ads).delivered(any(),any(),any(),eq(browser),any());
    }

    @Test void accountHistoryTakesPriorityOverBrowser() {
        UUID browser = UUID.randomUUID();
        when(identities.lockConsented(site,local)).thenReturn(true);
        when(identities.resolve(site,local)).thenReturn(browser);
        assertEquals(1,service.request(publisher,"feed","",local,account,Set.of()).adId());
        verify(interests,never()).profile(eq(browser),any());
        verify(ads).delivered(any(),any(),any(),eq(profile),any());
    }

    @Test void unmatchedAccountCannotUseBrowserWithoutConsent() {
        when(contacts.linkedProfile(site,account)).thenReturn(null);
        assertEquals(2,service.request(publisher,"feed","",local,account,Set.of()).adId());
        verify(identities,never()).resolve(any(),any());
        verify(ads).delivered(any(),any(),any(),isNull(),any());
    }

    @Test void slotIdsMustBelongToTheSignedSiteAndMatchTheLocalPosition() {
        assertNull(service.requestById(publisher,99,"feed","",local,account,Set.of()));
        verify(ads).activeSlot(site,99);
        verifyNoInteractions(interests);
        when(ads.activeSlot(site,1)).thenReturn(new AdSlot(1,site,"banner","广告","横幅","1200×240","ACTIVE"));
        assertNull(service.requestById(publisher,1,"feed","",local,account,Set.of()));
        verifyNoInteractions(interests);
    }
}
