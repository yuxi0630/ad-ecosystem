package com.adplatform.service;

import com.adplatform.dao.IdentityDao;
import com.adplatform.model.SignedSite;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ConsentLifecycleTest {
    final IdentityDao dao = mock(IdentityDao.class);
    final IdentityService service = new IdentityService(dao);
    final UUID site = UUID.randomUUID(), visitor = UUID.randomUUID(), account = UUID.randomUUID();
    final SignedSite shop = new SignedSite(1,site,"ADVERTISER","https://shop.example");

    @Test void withdrawalClearsBrowserAndCurrentShopAccount() {
        when(dao.consent(site,visitor,false,2)).thenReturn(true);
        service.consent(shop,visitor,false,2,account);
        verify(dao).revoke(site,visitor);
        verify(dao).clearAccount(AccountContactService.accountProfile(shop,account));
    }

    @Test void duplicateOrOlderWithdrawalCannotClearNewHistory() {
        service.consent(shop,visitor,false,2,account);
        verify(dao,never()).revoke(any(),any());
        verify(dao,never()).clearAccount(any());
    }

    @Test void mediaWithdrawalDoesNotEraseShopAccountHistory() {
        when(dao.consent(site,visitor,false,2)).thenReturn(true);
        service.consent(new SignedSite(1,site,"PUBLISHER","https://news.example"),visitor,false,2,account);
        verify(dao,never()).clearAccount(any());
    }

    @Test void noSyncCanStartOrCompleteWithoutConsent() {
        assertThrows(ResponseStatusException.class,()->service.start(shop,visitor,UUID.randomUUID()));
        assertThrows(ResponseStatusException.class,()->service.claim(shop,visitor,UUID.randomUUID(),UUID.randomUUID()));
        verify(dao,never()).associate(any(),any(),any());
    }
}
