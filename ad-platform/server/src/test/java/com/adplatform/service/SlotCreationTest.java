package com.adplatform.service;
import com.adplatform.dao.DeliveryDao;
import com.adplatform.model.AdSlot;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
class SlotCreationTest {
 final UUID site=UUID.randomUUID();
 AdSlot stored;
 boolean duplicate;
 final DeliveryDao dao=new DeliveryDao(null) {
   @Override public boolean publisherSite(UUID id) {return true;}
   @Override public String publisherWebsite(UUID id) {return "http://localhost:3003";}
   @Override public long insertSlot(UUID id,String code,String title,String format,String size,String status) {
     if(duplicate) throw new DuplicateKeyException("duplicate");
     stored=new AdSlot(1,id,code,title,format,size,status); return 1;
   }
   @Override public AdSlot slot(long id) {return stored;}
 };
 final PublisherOwnershipService owner=new PublisherOwnershipService(null) {
   @Override public void requireConnected(UUID id) {}
 };
 final OperationLogService audit=new OperationLogService(null,null,null) {
   @Override public void success(String module,String action,long id) {}
 };
 final SlotService service=new SlotService(dao,null,audit,owner);
 SlotService.Input input(String code) {return new SlotService.Input(site,"测试广告位",code,"ACTIVE");}
 @Test void allPresetPositionsMapToMediaCodes() {
   for(var position:com.adplatform.model.AdPosition.PRESETS) {
     var result=service.save("admin",true,null,input(position.positionCode()));
     assertEquals(position.positionCode(),result.code());
     assertEquals(position.format(),result.format()); assertEquals(position.size(),result.size());
   }
 }
 @Test void commentsPositionIsOnlyOfferedForNewsAndUsesFeedCreatives() {
   assertTrue(service.positionsForWebsite("http://localhost:3003/").stream().anyMatch(p -> p.positionCode().equals("article-comments")));
   assertFalse(service.positionsForWebsite("http://localhost:3004").stream().anyMatch(p -> p.positionCode().equals("article-comments")));
   assertEquals("feed",com.adplatform.model.AdPosition.find("article-comments").creativeFormat());
 }
 @Test void unknownPositionsAreRejectedBeforeWrite() {
   for(String code:List.of("", "unknown", "横幅"))
     assertThrows(ResponseStatusException.class,()->service.save("admin",true,null,input(code)));
   assertNull(stored);
 }
 @Test void duplicatePositionHasActionableError() {
   duplicate=true;
   assertEquals(409,assertThrows(ResponseStatusException.class,()->service.save("admin",true,null,input("banner"))).getStatusCode().value());
 }
 @Test void editingAnotherSiteIsRejected() {
   stored=new AdSlot(1,UUID.randomUUID(),"banner","广告位","横幅","728×90","ACTIVE");
   assertEquals(404,assertThrows(ResponseStatusException.class,()->service.save("admin",true,1L,input("banner"))).getStatusCode().value());
 }
 @Test void editingCannotChangePlacement() {
   stored=new AdSlot(1,site,"banner","广告位","横幅","728×90","ACTIVE");
   assertEquals(400,assertThrows(ResponseStatusException.class,()->service.save("admin",true,1L,input("sidebar"))).getStatusCode().value());
 }
}
