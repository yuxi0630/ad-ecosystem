package com.socialmedia.service;

import com.socialmedia.dao.AdReceiptDao;
import com.socialmedia.dao.SocialDao;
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
    private final org.springframework.jdbc.core.JdbcTemplate db;
    private final PlatformClient platform;
    private final AdEventService events;
    private final AdReceiptDao dao;
    private final VisitorService visitors;
    private final SocialDao users;

    public MediaAdService(PlatformClient platform, VisitorService visitors, AdReceiptDao dao, AdEventService events, SocialDao users, org.springframework.jdbc.core.JdbcTemplate db) {
        this.db=db;
        this.platform = platform;
        this.events = events;
        this.dao = dao;
        this.visitors = visitors;
        this.users = users;
    }

    public Object configuration() {
        if (!platform.configured()) return Map.of("positions", List.of());
        return platform.call("POST", "/api/site/ad-config", Map.of());
    }

    public JsonNode request(UUID viewer, UUID cookie, String username, UUID siteCode, String slot, long adSlotId, String context, List<Long> excludeAdIds) {
        if (!platform.configured()) return null;
        var authorization = users.advertisingAuthorizationForTarget(username,platform.contactPublicationTarget());
        var account = authorization.allowed() && !authorization.pending() ? users.advertisingSubject(username) : null;
        if (slot==null || !slot.matches("[a-z][a-z0-9-]{0,63}") || adSlotId<=0 || context.length()>60) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "广告位参数无效");
        if (!Boolean.TRUE.equals(db.queryForObject("SELECT EXISTS(SELECT 1 FROM media_ad_positions WHERE code=? AND status='ACTIVE')",Boolean.class,slot))) return null;
        if (excludeAdIds != null && (excludeAdIds.size() > 50 || excludeAdIds.stream().anyMatch(id -> id == null || id <= 0)))
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "广告去重参数无效");
        var body = new HashMap<String, Object>();
        body.put("excludeAdIds", excludeAdIds == null ? List.of() : excludeAdIds);
        body.put("adSlotId", adSlotId);
        body.put("positionCode", slot);
        body.put("siteCode", siteCode);
        body.put("contextCategory", context);
        var visitor = visitors.consented(cookie);
        if (visitor != null) {
            body.put("visitorId", visitor);

        }
        if (account != null) body.put("accountSubject", account);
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

    public Object forward(UUID viewer, String kind, UUID eventId, UUID deliveryId, OffsetDateTime timestamp) {
        return events.accept(viewer, kind, eventId, deliveryId, timestamp);
    }
}
