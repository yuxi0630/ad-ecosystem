package com.ecommerce.service;

import com.ecommerce.dao.ProductDao;
import com.ecommerce.model.Product;
import java.net.URI;
import java.time.OffsetDateTime;
import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CatalogSyncService {
    public record Snapshot(long productId, String category, List<String> tags, String targetUrl,
                           boolean promotable, OffsetDateTime version, String name, String description, String imageUrl,
                           boolean deleted) {}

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

    public String publicImage(String image) { return publicUrl.resolve(image).toString(); }

    public Snapshot snapshot(Product product) {
        return new Snapshot(product.id(), product.category(), product.tags(),
            publicUrl.resolve("/products/" + product.id()).toString(), product.status().equals("ON_SHELF"), product.version(),
            product.name(), product.description(), publicImage(product.imageUrl()), product.status().equals("DELETED"));
    }

    public enum Result { DONE, MORE, WAITING, RETRY }

    public Result flush() {
        if (linkedMerchant.isBlank()) return Result.DONE;
        PlatformConnection.Credential credential;
        try { credential = platform.catalogCredential(); }
        catch (ResponseStatusException exception) { return Result.WAITING; }
        var pending = products.pendingSync(linkedMerchant, credential.apiKey());
        for (var product : pending) {
            MDC.put("traceId", UUID.randomUUID().toString());
            try {
                var snapshot = snapshot(product);
                var result = platform.call("PUT", "/api/site/products", snapshot, credential);
                if (snapshot.deleted() && !result.path("deletionProcessed").asBoolean()) {
                    throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "广告平台尚未确认商品删除");
                }
                products.synced(product.id(), product.version(), credential.apiKey());
            } catch (ResponseStatusException e) {
                LOG.warn("catalog sync deferred product={} status={}", product.id(), e.getStatusCode().value());
                return Result.RETRY;
            } finally {
                MDC.remove("traceId");
            }
        }
        return pending.size() == 20 ? Result.MORE : Result.DONE;
    }
}

