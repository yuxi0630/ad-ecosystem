package com.ecommerce.service;

import com.ecommerce.dao.*;
import com.ecommerce.dao.BrowseDao.Pending;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.slf4j.*;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class BrowseService {
    private static final Logger LOG = LoggerFactory.getLogger(BrowseService.class);
    private final BrowseDao dao;
    private final VisitorService visitors;
    private final ProductDao products;
    private final PlatformClient platform;
    private final UserDao users;
    public BrowseService(BrowseDao dao, VisitorService visitors, ProductDao products, PlatformClient platform, UserDao users) {
        this.dao = dao;
        this.visitors = visitors;
        this.products = products;
        this.platform = platform;
        this.users = users;
    }

    public void collect(UUID visitor, long productId, UUID eventId, OffsetDateTime time, String username,
                        long consentVersion, long accountConsentVersion) {
        if (visitor == null || products.visible(productId) == null) return;
        var authorization = users.advertisingAuthorization(username);
        var account = authorization.allowed() && !authorization.pending() ? users.advertisingSubject(username) : null;
        if (username != null && account == null) return;
        if (accountConsentVersion > 0 && (account == null || authorization.version() != accountConsentVersion)) return;
        if (account != null && accountConsentVersion == 0) return;
        if (account == null && (visitors.personalized(visitor) == null || visitors.version(visitor) != consentVersion)) return;
        var now = OffsetDateTime.now();
        if (time.isBefore(now.minusMinutes(5)) || time.isAfter(now.plusMinutes(5))) return;
        var event = new Pending(eventId, visitor, productId, time, account, consentVersion, accountConsentVersion);
        if (dao.add(event)) send(event);
    }

    @Scheduled(fixedDelay = 5000)
    public void flush() {
        for (var event : dao.pending()) {
            MDC.put("traceId", UUID.randomUUID().toString());
            try { send(event); } finally { MDC.remove("traceId"); }
        }
    }

    private void send(Pending event) {
        if (event.accountSubject() != null) {
            if (!users.accountAuthorized(event.accountSubject(),event.accountConsentVersion())) return;
        } else if (visitors.personalized(event.visitorId()) == null
                || visitors.version(event.visitorId()) != event.consentVersion()) return;
        try {
            platform.call("POST", "/api/site/events/browse", event);
            dao.success(event.eventId());
            LOG.info("browse report event={} result=success", event.eventId());
        } catch (ResponseStatusException e) {
            dao.failure(event.eventId());
            LOG.warn("browse report event={} status={}", event.eventId(), e.getStatusCode().value());
        }
    }
}

