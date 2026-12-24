package com.adplatform.service;
import com.adplatform.dao.DeliveryDao;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class SlotConnectionTest {
    @Test void evenAdminCannotCreateSlotForUnconnectedSite() {
        var dao=new DeliveryDao(null) {
            @Override public boolean publisherSite(UUID site) {return true;}
            @Override public long insertSlot(UUID site,String code,String title,String format,String size,String status) {
                fail("Unconnected site must not write slots");return 0;
            }
        };
        var ownership=new PublisherOwnershipService(null) {
            @Override public void requireConnected(UUID site) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,"请先连接广告平台");
            }
        };
        var slots=new SlotService(dao,null,null,ownership);
        var input=new SlotService.Input(UUID.randomUUID(),"banner","banner","ACTIVE");
        assertEquals("请先连接广告平台",assertThrows(ResponseStatusException.class,()->slots.save("admin",true,null,input)).getReason());
    }
}
