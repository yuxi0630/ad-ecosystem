package com.ecommerce.service;

import com.ecommerce.dao.VisitorDao;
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

    public VisitorDao.Choice preference(UUID id) {
        var choice = dao.get(id);
        if (choice.allowed() && choice.synced()) {
            try {
                var status = platform.call("POST", "/api/site/identity/status", Map.of("visitorId", id));
                if (!status.path("synced").asBoolean()) dao.invalidateSync(id);
            } catch (ResponseStatusException exception) {
                LOG.debug("visitor identity status temporarily unavailable");
            }
        }
        return dao.get(id);
    }

    public boolean connectionReady() { return platform.configured(); }

    public void ensureVisitor(UUID id) { dao.ensureVisitor(id); }

    public UUID consented(UUID id) { return dao.get(id).allowed() ? id : null; }
    public long version(UUID id) { return dao.get(id).version(); }

    public void choose(UUID id, String choice, UUID account) {
        var previous = dao.get(id);
        if (previous.pending()) publish(new VisitorDao.Update(id, previous.consent(), previous.version(), previous.account()));
        if (!dao.choose(id, choice, account)) {
            throw new ResponseStatusException(org.springframework.http.HttpStatus.SERVICE_UNAVAILABLE,
                "撤回通知正在同步，请稍后再开启个性化广告");
        }
        var saved = dao.get(id);
        publish(new VisitorDao.Update(id, saved.consent(), saved.version(), saved.account()));
    }

    public UUID personalized(UUID id) {
        var choice = dao.get(id);
        return choice.synced() && choice.allowed() ? id : null;
    }

    public String recheck(UUID id,String path) {
        if(id==null || !dao.get(id).allowed()) return null;
        dao.invalidateSync(id);
        return start(id,path);
    }
    public String start(UUID id, String path) {
        UUID state = UUID.randomUUID();
        if (!dao.start(id, state, safePath(path))) return null;
        try {
            var result = platform.call("POST", "/api/site/identity/start", Map.of("visitorId", id, "state", state, "freshIdentity", dao.freshIdentity(id)));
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

    @Scheduled(fixedDelay = 5000)
    public void flushConsentUpdates() {
        if (!platform.configured()) return;
        for (var update : dao.pending()) {
            if (!publish(update)) break;
        }
    }

    private boolean publish(VisitorDao.Update update) {
        if (!platform.configured()) return false;
        try {
            var body = new HashMap<String,Object>();
            body.put("visitorId", update.visitor());
            body.put("choice", update.choice());
            body.put("version", update.version());
            if (update.account() != null) body.put("accountSubject", update.account());
            platform.call("POST", "/api/site/identity/consent", body);
            dao.reported(update.visitor(), update.version());
            return true;
        } catch (ResponseStatusException exception) {
            LOG.warn("visitor consent update deferred status={} reason={}", exception.getStatusCode().value(), exception.getReason());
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

