package com.ecommerce.service;

import com.ecommerce.model.Product;
import java.math.BigDecimal;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.ObjectMapper;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;
import com.ecommerce.dao.ProductDao;

class CatalogSyncServiceTest {
    final CatalogSyncService catalog = new CatalogSyncService(null, null, URI.create("http://localhost:3001"), "ecommerce");
    Product product(String status) {
        return new Product(42, 7, "ecommerce", "耳机", BigDecimal.TEN, "数码", List.of("无线"), "商品说明",
            "/visuals/headphones.jpg", status, OffsetDateTime.now(), null, null, null, null, null, null,
            null, null, null, List.of());
    }
    @Test void snapshotIncludesDisplayDataAndAbsoluteUrls() {
        var product = product("ON_SHELF");
        var snapshot = catalog.snapshot(product);
        assertEquals(product.name(), snapshot.name());
        assertEquals(product.description(), snapshot.description());
        assertEquals("http://localhost:3001/visuals/headphones.jpg", snapshot.imageUrl());
        assertEquals("http://localhost:3001/products/42", snapshot.targetUrl());
        assertEquals(product.version(), snapshot.version());
        assertTrue(snapshot.promotable());
    }
    @Test void offlineAndDeletedSnapshotsStopPromotionButOnlyDeletionIsMarked() {
        var offline = catalog.snapshot(product("OFF_SHELF"));
        var deleted = catalog.snapshot(product("DELETED"));
        assertFalse(offline.promotable());
        assertFalse(offline.deleted());
        assertFalse(deleted.promotable());
        assertTrue(deleted.deleted());
    }
    @Test void deletionIsRetriedUntilPlatformAcknowledgesIt() {
        var products = mock(ProductDao.class);
        var platform = mock(PlatformClient.class);
        var service = new CatalogSyncService(products, platform, URI.create("http://localhost:3001"), "ecommerce");
        var product = product("DELETED");
        var credential = new PlatformConnection.Credential("target", "secret");
        var mapper = new ObjectMapper();
        when(platform.catalogCredential()).thenReturn(credential);
        when(products.pendingSync("ecommerce", "target")).thenReturn(List.of(product));
        when(platform.call(eq("PUT"), eq("/api/site/products"), any(), eq(credential)))
            .thenReturn(mapper.createObjectNode(), mapper.createObjectNode().put("deletionProcessed", true));
        assertEquals(CatalogSyncService.Result.RETRY, service.flush());
        verify(products, never()).synced(anyLong(), any(), any());
        assertEquals(CatalogSyncService.Result.DONE, service.flush());
        verify(products).synced(product.id(), product.version(), "target");
    }
    @Test void reconnectUsesNewDestinationAndOnlyMarksSuccessfulSends() {
        var products = mock(ProductDao.class);
        var platform = mock(PlatformClient.class);
        var service = new CatalogSyncService(products, platform, URI.create("http://localhost:3001"), "ecommerce");
        var product = product("ON_SHELF");
        var oldCredential = new PlatformConnection.Credential("old-target", "secret");
        var newCredential = new PlatformConnection.Credential("new-target", "secret");
        when(platform.catalogCredential()).thenReturn(oldCredential, newCredential);
        when(products.pendingSync("ecommerce", "old-target")).thenReturn(List.of(product));
        when(products.pendingSync("ecommerce", "new-target")).thenReturn(List.of(product));
        service.flush();
        service.flush();
        verify(products).synced(product.id(), product.version(), "old-target");
        verify(products).synced(product.id(), product.version(), "new-target");
        when(platform.catalogCredential()).thenReturn(newCredential);
        when(platform.call(eq("PUT"), eq("/api/site/products"), any(), eq(newCredential)))
            .thenThrow(new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE));
        service.flush();
        verify(products, times(1)).synced(product.id(), product.version(), "new-target");
    }
}
