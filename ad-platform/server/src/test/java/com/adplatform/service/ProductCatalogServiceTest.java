package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.dto.AdRequests.Creative;
import com.adplatform.dto.ProductRequests.CatalogProduct;
import com.adplatform.model.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.springframework.aop.framework.ProxyFactory;
import org.springframework.transaction.TransactionDefinition;
import org.springframework.transaction.annotation.AnnotationTransactionAttributeSource;
import org.springframework.transaction.interceptor.TransactionInterceptor;
import org.springframework.transaction.support.*;
import org.springframework.web.server.ResponseStatusException;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class ProductCatalogServiceTest {
    final ProductCatalogDao products = mock(ProductCatalogDao.class);
    final AdDao ads = mock(AdDao.class);
    final CredentialDao credentials = mock(CredentialDao.class);
    final MemberService members = mock(MemberService.class);
    final OperationLogService audit = mock(OperationLogService.class);
    final ProductCatalogService catalog = new ProductCatalogService(products, ads, credentials, members, audit);
    final UUID site = UUID.randomUUID();
    final OffsetDateTime now = OffsetDateTime.now();

    CatalogProduct product(String target) {
        return new CatalogProduct(42, " 数码 ", List.of(" Wireless ", "wireless"), target,
            true, now, "耳机", "商品说明", "http://localhost:3001/image.jpg", false);
    }

    @Test void synchronizationNormalizesProductBeforeCheckingAffectedAds() {
        catalog.catalog(new SignedSite(7, site, "ADVERTISER", "http://localhost:3001"),
            product("http://localhost:3001/products/42"));
        var order = inOrder(products, ads);
        order.verify(products).catalog(eq(site), argThat(product -> product.category().equals("数码")
            && product.tags().equals(List.of("wireless"))));
        order.verify(ads).pauseUnavailableProduct(site, 42);
    }

    @Test void synchronizationRejectsAnotherSitesProductWithoutWriting() {
        var failure = assertThrows(ResponseStatusException.class, () -> catalog.catalog(
            new SignedSite(7, site, "ADVERTISER", "http://localhost:3001"),
            product("http://another.example/products/42")));
        assertEquals(400, failure.getStatusCode().value());
        verifyNoInteractions(products, ads);
    }

    @Test void deletedProductIsStoredAsUnavailableAndItsAdsArePaused() {
        var target = "http://localhost:3001/products/42";
        catalog.catalog(new SignedSite(7, site, "ADVERTISER", "http://localhost:3001"),
            new CatalogProduct(42, "数码", List.of("无线"), target, true, now, null, null, null, true));
        var order = inOrder(products, ads);
        order.verify(products).catalog(eq(site), argThat(product -> product.deleted() && !product.promotable()));
        order.verify(ads).pauseUnavailableProduct(site, 42);
    }

    @Test void failedAdCreationRollsBackTheTransactionThatAssociatesItsProduct() {
        var product = product("http://localhost:3001/products/42");
        when(members.own("merchant")).thenReturn(new Member(7, 9, "商家", "ADVERTISER", "商城",
            "http://localhost:3001", "APPROVED", "ACTIVE", null, null, null, now, now));
        when(credentials.credential(7)).thenReturn(new SiteCredential(site, "key", "ACTIVE", now, now));
        when(products.product(site, 42)).thenReturn(product);
        doAnswer(call -> {
            assertTrue(TransactionSynchronizationManager.isActualTransactionActive());
            return null;
        }).when(products).bind(site, 42);
        when(ads.insert(anyLong(), any(), any(), any(), any(), anyString()))
            .thenThrow(new IllegalStateException("insert failed"));
        var transactions = new RecordingTransactions();
        var advice = new TransactionInterceptor();
        advice.setTransactionManager(transactions);
        advice.setTransactionAttributeSource(new AnnotationTransactionAttributeSource());
        var proxy = new ProxyFactory(new AdService(ads, catalog, members, mock(AccountService.class), audit));
        proxy.addAdvice(advice);
        var service = (AdService) proxy.getProxy();
        var creative = new Creative("广告", "文案", "http://localhost:3001/ad.jpg", 42, "CPC",
            BigDecimal.ONE, BigDecimal.TEN, now, now.plusDays(30), "responsive", null);
        assertThrows(IllegalStateException.class, () -> service.create("merchant", creative));
        verify(products).bind(site, 42);
        assertTrue(transactions.rolledBack);
        assertFalse(transactions.committed);
        assertFalse(TransactionSynchronizationManager.isActualTransactionActive());
    }

    static class RecordingTransactions extends AbstractPlatformTransactionManager {
        boolean rolledBack, committed;
        @Override protected Object doGetTransaction() { return new Object(); }
        @Override protected void doBegin(Object transaction, TransactionDefinition definition) {}
        @Override protected void doCommit(DefaultTransactionStatus status) { committed = true; }
        @Override protected void doRollback(DefaultTransactionStatus status) { rolledBack = true; }
    }
}
