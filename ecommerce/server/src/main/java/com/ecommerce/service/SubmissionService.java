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
        long owner = linkedOwner(username);
        var prior = submissions.find(input.requestId(), owner);
        if (prior != null) return prior;
        var product = products.own(input.productId(), owner);
        if (product == null || !"ON_SHELF".equals(product.status())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "请选择自己的已上架商品");
        }
        var result = platform.call("POST", "/api/site/ads", Map.of("requestId", input.requestId(),
            "product", catalog.snapshot(product), "creative", creative(input)));
        long adId = result.path("id").asLong();
        if (adId <= 0) throw new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "广告平台响应异常");
        var row = submissions.record(input.requestId(), owner, product.id(), input.title(), input.totalBudget(), adId,
            result.path("auditStatus").asText(), result.path("reason").asText(null));
        LOG.info("ad submission product={} platformAd={}", product.id(), adId);
        return row;
    }

    public Submission withdraw(String username, UUID id) {
        var row = localSubmission(username, id);
        var result = platform.call("POST", path(row) + "/withdraw", null);
        submissions.refresh(row, result.path("auditStatus").asText(), null);
        return submissions.find(id, row.merchantId());
    }

    private long linkedOwner(String username) {
        if (!catalog.isLinked(username)) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "当前商家尚未关联广告平台站点");
        }
        return users.require(username).id();
    }

    private Submission localSubmission(String username, UUID id) {
        var row = submissions.find(id, linkedOwner(username));
        if (row == null) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "找不到该广告");
        return row;
    }

    private static String path(Submission submission) { return "/api/site/ads/" + submission.platformAdId(); }

    private Map<String, Object> creative(AdInput input) {
        var start = input.startTime();
        var end = input.endTime();
        if ((start == null) != (end == null)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "请同时填写投放开始时间和结束时间");
        }
        if (start != null && !end.isAfter(start)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "结束时间须晚于开始时间");
        }
        var creative = new HashMap<String, Object>(Map.of(
            "productId", input.productId(), "title", input.title(), "description", input.description(),
            "imageUrl", catalog.publicImage(input.imageUrl()), "billingType", input.billingType(),
            "totalBudget", input.totalBudget(), "unitPrice", input.unitPrice()));
        if (start != null) {
            creative.put("startTime", start);
            creative.put("endTime", end);
        }
        return creative;
    }

    public List<Submission> list(String username) {
        long owner = users.require(username).id();
        var saved = submissions.list(owner);
        // Limit synchronous refresh work and let the page show locally persisted status if the platform is unavailable.
        for (var row : saved.stream().limit(8).toList()) {
            try {
                var result = platform.call("GET", "/api/site/ads/" + row.platformAdId(), null);
                submissions.refresh(row, result.path("auditStatus").asText(), result.path("reason").asText(null));
            } catch (ResponseStatusException e) {
                LOG.warn("ad status refresh failed platformAd={} status={}", row.platformAdId(), e.getStatusCode().value());
                break;
            }
        }
        return submissions.list(owner);
    }
}

