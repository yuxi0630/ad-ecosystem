package com.adplatform.service;
import com.adplatform.dao.DeliveryDao;
import com.adplatform.model.AdSlot;
import com.adplatform.model.Member;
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
   @Override public UUID publisherSite(long member) {return site;}
   @Override public String publisherWebsite(UUID id) {return "http://localhost:3003";}
   @Override public long insertSlot(UUID id,String code,String title,String format,String size,String status) {
     if(duplicate) throw new DuplicateKeyException("duplicate");
     stored=new AdSlot(1,id,code,title,format,size,status); return 1;
   }
   @Override public AdSlot slot(long id) {return stored;}
 };
 final PublisherOwnershipService owner=new PublisherOwnershipService(null) {
   @Override public void requireConnected(UUID id) {}
   @Override public void requireOwner(Member member) {}
 };
 final OperationLogService audit=new OperationLogService(null,null,null) {
   @Override public void success(String module,String action,long id) {}
 };
 final MemberService members=new MemberService(null,null,null,null,null,null,null) {
   @Override public Member own(String user) {
     return new Member(7,8,"媒体","PUBLISHER","新闻站","http://localhost:3003","APPROVED","ACTIVE",null,null,null,null,null);
   }
 };
 final java.util.List<com.adplatform.model.AdPosition> positions=java.util.List.of(
   new com.adplatform.model.AdPosition("home-hero","首页主广告","横幅","960×240","banner","ACTIVE"),
   new com.adplatform.model.AdPosition("article-comments","评论区前","信息流","600×300","article-comments","ACTIVE"));
 final MediaPositionService catalog=org.mockito.Mockito.mock(MediaPositionService.class);
 final SlotService service=new SlotService(dao,members,audit,owner,catalog);
 SlotCreationTest() {org.mockito.Mockito.when(catalog.positions(site)).thenReturn(positions);}

 SlotService.Input input(String code) {return new SlotService.Input(site,"测试广告位",code,"ACTIVE");}
 @Test void allPresetPositionsMapToMediaCodes() {
   for(var position:positions) {
     var result=service.save("publisher",false,null,input(position.positionCode()));
     assertEquals(position.positionCode(),result.code());
     assertEquals(position.format(),result.format()); assertEquals(position.size(),result.size());
   }
 }
 @Test void readsPositionsFromAuthorizedMediaInsteadOfWebsitePresets() {
   assertEquals(positions,service.positions("publisher",false,null));
 }
 @Test void unknownPositionsAreRejectedBeforeWrite() {
   for(String code:List.of("", "unknown", "横幅"))
     assertThrows(ResponseStatusException.class,()->service.save("publisher",false,null,input(code)));
   assertNull(stored);
 }
 @Test void duplicatePositionHasActionableError() {
   duplicate=true;
   assertEquals(409,assertThrows(ResponseStatusException.class,()->service.save("publisher",false,null,input("home-hero"))).getStatusCode().value());
 }
 @Test void editingAnotherSiteIsRejected() {
   stored=new AdSlot(1,UUID.randomUUID(),"banner","广告位","横幅","728×90","ACTIVE");
   assertEquals(404,assertThrows(ResponseStatusException.class,()->service.save("publisher",false,1L,input("home-hero"))).getStatusCode().value());
 }
 @Test void editingCannotChangePlacement() {
   stored=new AdSlot(1,site,"banner","广告位","横幅","728×90","ACTIVE");
   assertEquals(400,assertThrows(ResponseStatusException.class,()->service.save("publisher",false,1L,input("article-comments"))).getStatusCode().value());
 }
}
