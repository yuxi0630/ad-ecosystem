package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.dto.AdRequests.*;
import com.adplatform.dto.ProductRequests.*;
import com.adplatform.model.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdProductBindingTest {
    final AdDao ads = mock(AdDao.class);
    final ProductCatalogDao products = mock(ProductCatalogDao.class);
    final CredentialDao credentials = mock(CredentialDao.class);
    final MemberService members = mock(MemberService.class);
    final OperationLogService audit = mock(OperationLogService.class);
    final UUID site = UUID.randomUUID();
    final ProductCatalogService catalog = new ProductCatalogService(products, ads, credentials, members, audit);
    final AdService service = new AdService(ads, catalog, members, mock(AccountService.class), audit);
    final OffsetDateTime now = OffsetDateTime.now();

    Member member(String type, String review, String status) {
        return new Member(7, 9, "商家", type, "商城", "http://localhost:3001", review, status,
            null, null, null, now, now);
    }
    CatalogProduct product(boolean onShelf) {
        return new CatalogProduct(42, "数码", List.of("无线"), "http://localhost:3001/products/42",
            onShelf, now, "耳机", "商品说明", "http://localhost:3001/image.jpg", false);
    }
    Creative creative() {
        return new Creative("广告", "文案", "https://example.test/ad.jpg", 42, "CPC",
            BigDecimal.ONE, BigDecimal.TEN, now, now.plusDays(30), "responsive", null);
    }
    void failure(int status, Runnable action) {
        assertEquals(status, assertThrows(ResponseStatusException.class, action::run).getStatusCode().value());
    }
    @BeforeEach void setup() {
        when(members.own("merchant")).thenReturn(member("ADVERTISER", "APPROVED", "ACTIVE"));
        when(credentials.credential(7)).thenReturn(new SiteCredential(site, "key", "ACTIVE", now, now));
        when(products.product(site, 42)).thenReturn(product(true));
    }
    @Test void onlyApprovedActiveAdvertisersCanCreateBindOrList() {
        for (var member : List.of(member("ADVERTISER", "PENDING", "ACTIVE"),
                member("ADVERTISER", "REJECTED", "ACTIVE"), member("ADVERTISER", "APPROVED", "DISABLED"),
                member("PUBLISHER", "APPROVED", "ACTIVE"))) {
            when(members.own("merchant")).thenReturn(member);
            failure(403, () -> catalog.bindProduct("merchant", 42));
            failure(403, () -> catalog.products("merchant"));
            failure(403, () -> service.create("merchant", creative()));
        }
        verifyNoInteractions(ads, products);
    }
    @Test void catalogIsScopedToTheMerchantsCredential() {
        catalog.products("merchant");
        verify(products).products(site);
        when(products.product(site, 42)).thenReturn(null);
        failure(409, () -> catalog.bindProduct("merchant", 42));
        failure(409, () -> service.create("merchant", creative()));
        verify(products, never()).bind(any(), anyLong());
    }
    @Test void disabledCredentialCannotBindOrCreate() {
        when(credentials.credential(7)).thenReturn(new SiteCredential(site, "key", "DISABLED", now, now));
        failure(409, () -> catalog.bindProduct("merchant", 42));
        failure(409, () -> service.create("merchant", creative()));
        verifyNoInteractions(ads, products);
    }
    @Test void bindingIsExplicitAndIdempotent() {
        catalog.bindProduct("merchant", 42);
        verify(products).bind(site, 42);
        verify(audit).success("PRODUCTS", "BIND", 42);
        when(products.bound(site, 42)).thenReturn(true);
        catalog.bindProduct("merchant", 42);
        verify(products, times(1)).bind(site, 42);
        verify(audit, times(1)).success("PRODUCTS", "BIND", 42);
    }
    @Test void offlineProductsCannotBeBoundOrAdvertised() {
        when(products.product(site, 42)).thenReturn(product(false));
        failure(409, () -> catalog.bindProduct("merchant", 42));
        failure(409, () -> service.create("merchant", creative()));
        verify(products, never()).bind(any(), anyLong());
        verify(ads, never()).insert(anyLong(), any(), any(), any(), any(), anyString());
    }
    @Test void newProductIsAutomaticallyAssociatedWhenSubmitting() {
        service.create("merchant", creative());
        verify(products).bind(site, 42);
        verify(audit).success("PRODUCTS", "BIND", 42);
        verify(ads).insert(eq(7L), eq(site), isNull(), any(), eq(product(true)), eq("PENDING"));
    }
    @Test void invalidCreativeDoesNotAssociateProduct() {
        var input = creative();
        var invalid = new Creative(input.title(), input.description(), "invalid", input.productId(), input.billingType(),
            input.unitPrice(), input.totalBudget(), input.startTime(), input.endTime(), input.slotFormat(), null);
        failure(400, () -> service.create("merchant", invalid));
        verify(products, never()).bind(any(), anyLong());
        verify(ads, never()).insert(anyLong(), any(), any(), any(), any(), anyString());
    }
    @Test void boundProductCreatesPendingAdAndSubmissionAudit() {
        when(products.bound(site, 42)).thenReturn(true);
        when(ads.insert(eq(7L), eq(site), isNull(), any(), any(), eq("PENDING"))).thenReturn(88L);
        service.create("merchant", creative());
        verify(ads).insert(eq(7L), eq(site), isNull(), any(), eq(product(true)), eq("PENDING"));
        verify(audit).success("ADS", "CREATE", 88);
        verify(audit).success("ADS", "SUBMIT", 88);
        verify(products, never()).bind(any(), anyLong());
    }
    @Test void confirmingEditsSubmitsForReview() {
        when(products.bound(site, 42)).thenReturn(true);
        for (String status : List.of("DRAFT", "REJECTED", "APPROVED")) {
            when(ads.get(88, true)).thenReturn(ad(status));
            service.update("merchant", 88, creative());
        }
        verify(ads, times(3)).auditStatus(88, "PENDING", null);
        verify(audit, times(3)).success("ADS", "SUBMIT", 88);
    }
    @Test void pendingAdsCannotBeEdited() {
        when(ads.get(88, true)).thenReturn(ad("PENDING"));
        failure(409, () -> service.update("merchant", 88, creative()));
        verify(ads, never()).edit(anyLong(), any(), any());
    }
    @Test void duplicateAdsAreRejected() {
        when(ads.hasCurrentAd(site, 42, 0)).thenReturn(true);
        failure(409, () -> service.create("merchant", creative()));
        verify(products, never()).bind(any(), anyLong());
    }
    @Test void submitAndStartRecheckTheProductShelfStatus() {
        when(products.bound(site, 42)).thenReturn(true);
        when(products.product(site, 42)).thenReturn(product(false));
        when(ads.get(88, true)).thenReturn(ad("DRAFT"));
        failure(409, () -> service.submit("merchant", 88));
        when(ads.get(88, true)).thenReturn(ad("APPROVED"));
        failure(409, () -> service.delivery("merchant", 88, "ACTIVE"));
        verify(ads, never()).delivery(anyLong(), anyString());
    }
    @Test void oldSiteSubmissionCannotCreateAds() {
        failure(410, () -> service.siteSubmit(null, null));
        verifyNoInteractions(ads, products);
    }
    @Test void ownerCanLogicallyDeleteAdsInEveryVisibleState() {
        for (String state : List.of("DRAFT", "PENDING", "APPROVED", "REJECTED")) {
            when(ads.get(88, true)).thenReturn(ad(state));
            service.delete("merchant", 88);
        }
        verify(ads, times(4)).auditStatus(88, "DELETED", null);
        verify(audit, times(4)).success("ADS", "DELETE", 88);
        verify(ads, never()).edit(anyLong(), any(), any());
    }
    @Test void deletionRejectsForeignOrAlreadyRemovedAds() {
        var foreign = member("ADVERTISER", "APPROVED", "ACTIVE");
        when(members.own("other")).thenReturn(new Member(8, foreign.accountId(), foreign.memberName(),
            foreign.memberType(), foreign.websiteName(), foreign.websiteUrl(), foreign.reviewStatus(), foreign.status(),
            null, null, null, now, now));
        when(ads.get(88, true)).thenReturn(ad("APPROVED"));
        failure(404, () -> service.delete("other", 88));
        for (String state : List.of("DELETED", "WITHDRAWN")) {
            when(ads.get(88, true)).thenReturn(ad(state));
            failure(404, () -> service.delete("merchant", 88));
        }
        verify(ads, never()).auditStatus(anyLong(), anyString(), any());
        verifyNoInteractions(audit);
    }
    Ad ad(String review) {
        return new Ad(88, 7, site, 42, "广告", "文案", "https://example.test/ad.jpg",
            product(true).targetUrl(), "数码", List.of("无线"), "CPC", BigDecimal.ONE, BigDecimal.TEN,
            BigDecimal.ZERO, now, now.plusDays(30), review, "INACTIVE", null, "responsive", null);
    }
}
