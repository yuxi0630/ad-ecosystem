package com.ecommerce.service;

import com.ecommerce.dao.*;
import com.ecommerce.dao.SubmissionDao.Submission;
import com.ecommerce.dto.ShopRequests.AdInput;
import java.util.*;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class SubmissionService {
    private static final Logger LOG = LoggerFactory.getLogger(SubmissionService.class);
    private final UserService users;
    private final ProductDao products;
    private final SubmissionDao submissions;
    private final PlatformClient platform;
    private final CatalogSyncService catalog;

    public SubmissionService(UserService users, ProductDao products, SubmissionDao submissions, PlatformClient platform,
                             CatalogSyncService catalog) {
        this.users = users;
        this.products = products;
        this.submissions = submissions;
        this.platform = platform;
        this.catalog = catalog;
    }

    public Submission submit(String username, AdInput input) {
        if (!catalog.isLinked(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "当前商家尚未关联广告平台站点");
        }
        long owner = users.require(username).id();
        var prior = submissions.find(input.requestId(), owner);
        if (prior != null) return prior;
        var product = products.own(input.productId(), owner);
        if (product == null || !"ON_SHELF".equals(product.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "请选择自己的已上架商品");
        }
        var creative = Map.of("productId", product.id(), "title", input.title(), "description", input.description(),
            "imageUrl", catalog.publicImage(input.imageUrl()), "billingType", input.billingType(),
            "totalBudget", input.totalBudget(), "unitPrice", input.unitPrice());
        var result = platform.call("POST", "/api/site/ads", Map.of("requestId", input.requestId(),
            "product", catalog.snapshot(product), "creative", creative));
        long adId = result.path("id").asLong();
        if (adId <= 0) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "广告平台响应异常");
        var row = submissions.record(input.requestId(), owner, product.id(), input.title(), input.totalBudget(), adId,
            result.path("auditStatus").asText(), result.path("reason").asText(null));
        LOG.info("ad submission product={} platformAd={}", product.id(), adId);
        return row;
    }

    public List<Submission> list(String username) {
        long owner = users.require(username).id();
        var saved = submissions.list(owner);
        // Limit synchronous refresh work and let the page show locally persisted status if the platform is unavailable.
        for (var row : saved.stream().limit(8).toList()) {
            try {
                var result = platform.call("GET", "/api/site/ads/" + row.platformAdId(), null);
                submissions.refresh(row.id(), owner, result.path("auditStatus").asText(), result.path("reason").asText(null));
            } catch (ResponseStatusException e) {
                LOG.warn("ad status refresh failed platformAd={} status={}", row.platformAdId(), e.getStatusCode().value());
                break;
            }
        }
        return submissions.list(owner);
    }
}

