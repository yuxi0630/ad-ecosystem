package com.socialmedia.service;

import com.socialmedia.dao.MediaAdDao;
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
    private final PlatformClient platform;
    private final MediaAdDao dao;
    private final VisitorService visitors;
    private final SocialDao users;

    public MediaAdService(PlatformClient platform, VisitorService visitors, MediaAdDao dao, SocialDao users) {
        this.platform = platform;
        this.dao = dao;
        this.visitors = visitors;
        this.users = users;
    }

    public JsonNode request(UUID viewer, UUID cookie, String username, String slot, String context) {
        var account = username == null ? null : users.advertisingSubject(username);
        if (slot.length() > 16 || !dao.enabled(slot) || context.length() > 60) throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "广告位参数无效");
        var body = new HashMap<String, Object>();
        body.put("slot", slot);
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

