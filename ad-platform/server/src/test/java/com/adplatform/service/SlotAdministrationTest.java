package com.adplatform.service;

import com.adplatform.dao.DeliveryDao;
import com.adplatform.model.AdSlot;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SlotAdministrationTest {
    final DeliveryDao dao=mock(DeliveryDao.class);
    final MemberService members=mock(MemberService.class);
    final PublisherOwnershipService ownership=mock(PublisherOwnershipService.class);
    final OperationLogService audit=mock(OperationLogService.class);
    final SlotService service=new SlotService(dao,members,audit,ownership,null);

    @Test void administratorCanReadAllSlotWebsites() {
        var slot=new AdSlot(1,UUID.randomUUID(),"feed","广告位","信息流","600×300","ACTIVE",
            "澄明资讯","https://news.example","news_owner");
        when(dao.slots(null)).thenReturn(List.of(slot));
        assertEquals("news_owner",service.list("admin",true).getFirst().publisherUsername());
        verifyNoInteractions(members,ownership,audit);
    }

    @Test void administratorCannotCreateEditEnableDisableOrDeleteSlots() {
        for(String status:List.of("ACTIVE","DISABLED")) {
            var input=new SlotService.Input(UUID.randomUUID(),"广告位","feed",status);
            assertEquals(403,assertThrows(ResponseStatusException.class,()->service.save("admin",true,null,input)).getStatusCode().value());
            assertEquals(403,assertThrows(ResponseStatusException.class,()->service.save("admin",true,1L,input)).getStatusCode().value());
        }
        assertEquals(403,assertThrows(ResponseStatusException.class,()->service.delete("admin",true,1)).getStatusCode().value());
        verifyNoInteractions(dao,members,ownership,audit);
    }
}
