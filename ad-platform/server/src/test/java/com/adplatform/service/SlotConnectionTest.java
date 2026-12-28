package com.adplatform.service;
import com.adplatform.dao.DeliveryDao;
import com.adplatform.model.Member;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class SlotConnectionTest {
    @Test void publisherCannotCreateSlotForUnconnectedSite() {
        UUID site=UUID.randomUUID();
        var dao=new DeliveryDao(null) {
            @Override public boolean publisherSite(UUID site) {return true;}
            @Override public UUID publisherSite(long member) {return site;}
            @Override public long insertSlot(UUID site,String code,String title,String format,String size,String status) {
                fail("Unconnected site must not write slots");return 0;
            }
        };
        var ownership=new PublisherOwnershipService(null) {
            @Override public void requireOwner(Member member) {}
            @Override public void requireConnected(UUID site) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN,"请先连接广告平台");
            }
        };
        var members=new MemberService(null,null,null,null,null,null,null) {
            @Override public Member own(String user) {
                return new Member(7,8,"媒体","PUBLISHER","新闻站","http://localhost:3003","APPROVED","ACTIVE",null,null,null,null,null);
            }
        };
        var slots=new SlotService(dao,members,null,ownership,null);
        var input=new SlotService.Input(UUID.randomUUID(),"banner","banner","ACTIVE");
        assertEquals("请先连接广告平台",assertThrows(ResponseStatusException.class,()->slots.save("publisher",false,null,input)).getReason());
    }
}
