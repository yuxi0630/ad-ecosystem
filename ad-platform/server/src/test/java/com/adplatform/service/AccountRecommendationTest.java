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
        service.request(publisher,"feed","",local,account,Set.of());
        verify(interests).profile(eq(browser),any());
    }
}
