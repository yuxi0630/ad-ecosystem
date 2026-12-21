package com.ecommerce.service;

import com.ecommerce.dao.ProductDao;
import com.ecommerce.model.Product;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CatalogSyncService {
    public record Snapshot(long productId, String category, List<String> tags, String targetUrl,
                           boolean promotable, OffsetDateTime version) {}

    private static final Logger LOG = LoggerFactory.getLogger(CatalogSyncService.class);
    private final ProductDao products;
    private final PlatformClient platform;
    private final URI publicUrl;
    private final String linkedMerchant;

    public CatalogSyncService(ProductDao products, PlatformClient platform,
                              @Value("${SITE_PUBLIC_URL:http://localhost:3001}") URI publicUrl,
                              @Value("${ECOMMERCE_LINKED_MERCHANT:ecommerce}") String linkedMerchant) {
        this.products = products;
        this.platform = platform;
        this.publicUrl = publicUrl;
        this.linkedMerchant = linkedMerchant;
    }

    public boolean isLinked(String username) { return !linkedMerchant.isBlank() && linkedMerchant.equals(username); }

    public String publicImage(String image) { return publicUrl.resolve(image).toString(); }

    public Snapshot snapshot(Product product) {
        return new Snapshot(product.id(), product.category(), product.tags(),
            publicUrl.resolve("/products/" + product.id()).toString(), product.status().equals("ON_SHELF"), product.version());
    }

    @Scheduled(fixedDelayString = "${ECOMMERCE_CATALOG_SYNC_DELAY:5000}")
    public void flush() {
        if (linkedMerchant.isBlank()) return;
        for (var product : products.pendingSync(linkedMerchant)) {
            MDC.put("traceId", UUID.randomUUID().toString());
            try {
                platform.call("PUT", "/api/site/products", snapshot(product));
                products.synced(product.id(), product.version());
            } catch (ResponseStatusException e) {
                LOG.warn("catalog sync deferred product={} status={}", product.id(), e.getStatusCode().value());
                break;
            } finally {
                MDC.remove("traceId");
            }
        }
    }
}

