package com.socialmedia.service;

import com.socialmedia.dao.VisitorDao;
import java.net.URI;
import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.web.server.ResponseStatusException;

@Service
public class VisitorService {
    private static final Logger LOG = LoggerFactory.getLogger(VisitorService.class);
    private final VisitorDao dao;
    private final PlatformClient platform;
    private final URI publicPlatform;

    public VisitorService(VisitorDao dao, PlatformClient platform,
                         @Value("${PLATFORM_PUBLIC_URL:http://localhost:3002}") URI publicPlatform) {
        this.dao = dao;
        this.platform = platform;
        this.publicPlatform = publicPlatform;
    }

    public String consent(UUID id) { return dao.get(id).consent(); }

    public UUID personalized(UUID id) {
        var choice = dao.get(id);
        return choice.synced() && "granted".equals(choice.consent()) ? id : null;
    }

    public String set(UUID id, String choice, String path) {
        var previous = dao.get(id);
        dao.choose(id, choice);
        if (previous.pendingRevoke() || "denied".equals(choice) && dao.get(id).pendingRevoke()) {
            if (!revoke(id)) return null;
        }
        if (!"granted".equals(choice)) return null;
        UUID state = UUID.randomUUID();
        if (!dao.start(id, state, safePath(path))) return null;
        try {
            var result = platform.call("POST", "/api/site/identity/start", Map.of("visitorId", id, "state", state));
            var ticket = UUID.fromString(result.path("ticket").asText());
            return publicPlatform.resolve("/api/identity/sync?ticket=" + ticket).toString();
        } catch (ResponseStatusException | IllegalArgumentException e) {
            LOG.warn("cookie synchronization start=unavailable");
            return null;
        }
    }

    public URI callback(UUID id, UUID state, UUID code) {
        if (id == null) return URI.create("/");
        String target = dao.callback(id, state);
        if (target == null) return URI.create("/");
        try {
            platform.call("POST", "/api/site/identity/claim", Map.of("visitorId", id, "state", state, "code", code));
            dao.finish(id, state);
            LOG.info("cookie synchronization result=success");
        } catch (ResponseStatusException e) {
            LOG.warn("cookie synchronization result=failed status={}", e.getStatusCode().value());
        }
        return URI.create(target);
    }

    @Scheduled(fixedDelay = 10000)
    public void flushRevocations() {
        for (var id : dao.revocations()) {
            MDC.put("traceId", UUID.randomUUID().toString());
            try {
                if (!revoke(id)) break;
            } finally { MDC.remove("traceId"); }
        }
    }

    private boolean revoke(UUID id) {
        try {
            platform.call("POST", "/api/site/identity/revoke", Map.of("visitorId", id));
            dao.revoked(id);
            LOG.info("visitor consent result=withdrawn");
            return true;
        } catch (ResponseStatusException e) {
            LOG.warn("visitor revocation status=deferred");
            return false;
        }
    }

    private static String safePath(String input) {
        try {
            URI uri = URI.create(input);
            if (input.startsWith("/") && !input.startsWith("//") && uri.getRawAuthority() == null
                    && !uri.getPath().startsWith("//") && !uri.getPath().contains("\\")) return input;
        } catch (IllegalArgumentException e) {
            // A malformed return path falls back to the homepage.
        }
        return "/";
    }
}

