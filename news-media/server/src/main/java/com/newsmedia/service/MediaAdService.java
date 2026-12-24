package com.newsmedia.service;

import com.newsmedia.dao.AdReceiptDao;
import com.newsmedia.dao.ReaderDao;
import java.time.OffsetDateTime;
import java.util.*;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.JsonNode;

@Service
public class MediaAdService {
    private static final Logger LOG = LoggerFactory.getLogger(MediaAdService.class);
    private final PlatformClient platform;
    private final AdReceiptDao dao;
    private final VisitorService visitors;
    private final ReaderDao users;

    public MediaAdService(PlatformClient platform, VisitorService visitors, AdReceiptDao dao, ReaderDao users) {
        this.platform = platform;
        this.dao = dao;
        this.visitors = visitors;
        this.users = users;
    }

    public JsonNode configuration() {
        return platform.call("POST", "/api/site/ad-config", Map.of());
    }

    public JsonNode request(UUID viewer, UUID cookie, String username, UUID siteCode, String slot, String context, List<Long> excludeAdIds) {
        var account = username == null ? null : users.advertisingSubject(username);
        if (slot.length() > 16 || !Set.of("banner", "sidebar", "feed", "article-comments").contains(slot) || context.length() > 60) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "广告位参数无效");
        if (excludeAdIds != null && (excludeAdIds.size() > 50 || excludeAdIds.stream().anyMatch(id -> id == null || id <= 0)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "广告去重参数无效");
        var body = new HashMap<String, Object>();
        body.put("excludeAdIds", excludeAdIds == null ? List.of() : excludeAdIds);
        body.put("positionCode", slot);
        body.put("siteCode", siteCode);
        body.put("contextCategory", context);
        var visitor = visitors.personalized(cookie);
        if (visitor != null) {
            body.put("visitorId", visitor);
            if (account != null) body.put("accountSubject", account);
        }
        try {
            var result = platform.call("POST", "/api/site/ads/request", body);
            if (result != null && !result.isNull()) {
                dao.issue(UUID.fromString(result.path("deliveryId").asText()), viewer);
            }
            return result;
        } catch (ResponseStatusException e) {
            LOG.warn("ad request failed slot={} status={}", slot, e.getStatusCode().value());
            return null;
        }
    }

    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 3600000)
    public void expireReceipts() { dao.expire(); }

    public JsonNode forward(UUID viewer, String kind, UUID eventId, UUID deliveryId, OffsetDateTime timestamp) {
        if (!dao.owns(deliveryId, viewer)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "广告分发记录不存在");
        return platform.call("POST", "/api/site/events/" + kind,
            Map.of("eventId", eventId, "deliveryId", deliveryId, "timestamp", timestamp));
    }
}

