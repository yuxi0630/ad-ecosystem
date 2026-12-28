package com.adplatform.service;

import com.adplatform.dao.DeliveryDao;
import com.adplatform.model.AdSlot;
import com.adplatform.model.Member;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;

class SlotDeletionTest {
    final UUID site = UUID.randomUUID();
    AdSlot stored = new AdSlot(1, site, "banner", "顶部广告", "横幅", "1200×240", "ACTIVE");
    boolean deleted;
    final DeliveryDao dao = new DeliveryDao(null) {
        @Override public UUID publisherSite(long member) { return site; }
        @Override public AdSlot slot(long id) { return deleted ? null : stored; }
        @Override public boolean deleteSlot(long id, UUID owner) {
            assertEquals(stored.siteId(), owner);
            deleted = true;
            return true;
        }
    };
    final MemberService members = new MemberService(null, null, null, null, null, null, null) {
        @Override public Member own(String user) {
            return new Member(7, 8, "媒体", "PUBLISHER", "媒体站", "https://media.example", "APPROVED", "ACTIVE", null, null, null, null, null);
        }
    };
    final PublisherOwnershipService ownership = new PublisherOwnershipService(null) {
        @Override public void requireOwner(Member member) {}
        @Override public void requireConnected(UUID site) {}
    };
    final OperationLogService audit = new OperationLogService(null, null, null) {
        @Override public void success(String module, String action, long id) { assertEquals("DELETE", action); }
    };
    final SlotService service = new SlotService(dao, members, audit, ownership,null);

    @Test void publisherCanDeleteOwnSlotAndCannotDeleteItTwice() {
        service.delete("publisher", false, 1);
        assertTrue(deleted);
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> service.delete("publisher", false, 1)).getStatusCode().value());
    }

    @Test void publisherCannotDeleteAnotherSitesSlot() {
        stored = new AdSlot(1, UUID.randomUUID(), "banner", "其他站广告", "横幅", "1200×240", "ACTIVE");
        assertEquals(404, assertThrows(ResponseStatusException.class,
            () -> service.delete("publisher", false, 1)).getStatusCode().value());
        assertFalse(deleted);
    }

    @Test void administratorCannotDeleteDisabledSlot() {
        stored = new AdSlot(1, site, "banner", "顶部广告", "横幅", "1200×240", "DISABLED");
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.delete("admin", true, 1)).getStatusCode().value());
        assertFalse(deleted);
    }
}
