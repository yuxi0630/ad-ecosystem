package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.model.*;
import java.time.*;
import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import tools.jackson.databind.ObjectMapper;

@Service
public class InterestService {
    public record Weights(Map<String, Double> categories, Map<String, Double> tags) {}
    public record Profile(List<BrowseEvent> history, Weights weights) {}
    private static final Logger LOG = LoggerFactory.getLogger(InterestService.class);
    private final InterestDao interests;
    private final IdentityDao identities;
    private final ProductCatalogDao products;
    private final ObjectMapper json;
    private final OperationLogService audit;
    private final double halfLife;
    private final int window;

    public InterestService(InterestDao interests, IdentityDao identities, ProductCatalogDao products, ObjectMapper json,
                           OperationLogService audit,
                           @Value("${app.recommendation.half-life-days:2}") double halfLife,
                           @Value("${app.recommendation.window-days:30}") int window) {
        if (!Double.isFinite(halfLife) || halfLife <= 0 || window < 1) throw new IllegalArgumentException("Invalid interest settings");
        this.interests = interests;
        this.identities = identities;
        this.products = products;
        this.json = json;
        this.audit = audit;
        this.halfLife = halfLife;
        this.window = window;
    }

    @Transactional
    public void record(SignedSite site, UUID eventId, UUID visitor, long productId, OffsetDateTime time, UUID account, long consentVersion, long accountConsentVersion) {
        if (!site.memberType().equals("ADVERTISER")) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "站点类型无效");
        var now = OffsetDateTime.now(ZoneOffset.UTC);
        if (time.isAfter(now.plusMinutes(5)) || time.isBefore(now.minusDays(window))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "浏览事件已过期或时间无效");
        }
        boolean cookieAllowed = identities.lockConsented(site.siteId(), visitor, consentVersion);
        boolean accountAllowed = identities.lockAccountConsented(site.siteId(), account, accountConsentVersion);
        if ((account != null && !accountAllowed) || (!cookieAllowed && !accountAllowed)) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "未获得个性化授权");
        }
        var id = cookieAllowed ? identities.resolve(site.siteId(), visitor) : null;
        if (id != null && !identities.lockAuthorized(id)) id = null;
        UUID accountProfile = account == null ? null : AccountContactService.accountProfile(site, account);
        if (accountProfile != null) {
            identities.ensureProfile(accountProfile);
            if (!identities.lockAuthorized(accountProfile)) {
                throw new ResponseStatusException(HttpStatus.CONFLICT, "账号兴趣档案不可用");
            }
        }
        // Logged-in browsing can use the account profile even when Cookie Sync is unavailable.
        if (id == null) id = accountProfile;
        if (id == null) throw new ResponseStatusException(HttpStatus.CONFLICT, "未建立已授权的访客关联");
        var product = products.product(site.siteId(), productId);
        if (product == null || !product.promotable()) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "商品不可采集");
        var browse = new BrowseEvent(site.siteId(), productId, product.category(), product.tags(), time);
        boolean created = interests.insert(eventId, id, accountProfile, browse);
        if (created) {
            persist(id, profile(id, now).weights());
            if (accountProfile != null && !accountProfile.equals(id)) persist(accountProfile, profile(accountProfile, now).weights());
        }
        LOG.info("browse event={} result={}", eventId, created ? "stored" : "duplicate");
    }

    public Profile profile(UUID visitor, OffsetDateTime now) {
        var history = interests.history(visitor, now.minusDays(window));
        var categories = new HashMap<String, Double>();
        var tags = new HashMap<String, Double>();
        for (var event : history) {
            double weight = browseWeight(event, now);
            categories.merge(event.category(), weight, Double::sum);
            for (String tag : event.tags()) tags.merge(tag, weight, Double::sum);
        }
        return new Profile(history, new Weights(normalize(categories), normalize(tags)));
    }

    double browseWeight(BrowseEvent event, OffsetDateTime now) {
        double ageDays = Math.max(0, Duration.between(event.time(), now).toSeconds() / 86400.0);
        return Math.pow(2, -ageDays / halfLife);
    }

    private static Map<String, Double> normalize(Map<String, Double> weights) {
        double total = weights.values().stream().mapToDouble(Double::doubleValue).sum();
        if (total > 0) weights.replaceAll((key, value) -> value / total);
        return weights;
    }

    public List<Map<String, Object>> list() { return interests.profiles(); }

    public Map<String, Object> detail(UUID visitor) {
        if (!identities.hasVisitor(visitor)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "访客不存在");
        return Map.of("id", visitor, "profile", profile(visitor, OffsetDateTime.now()), "sites", interests.sites(visitor));
    }

    @Transactional
    public Map<String, Object> rebuild(UUID visitor) {
        if (!identities.lockAuthorized(visitor)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "访客不存在");
        var result = detail(visitor);
        persist(visitor, ((Profile) result.get("profile")).weights());
        audit.targetSuccess("INTEREST", "REBUILD", visitor.toString());
        return result;
    }

    @Transactional
    public void clear(UUID visitor) {
        if (!identities.lockAuthorized(visitor)) throw new ResponseStatusException(HttpStatus.NOT_FOUND, "访客不存在");
        interests.clear(visitor);
        audit.targetSuccess("INTEREST", "CLEAR", visitor.toString());
    }

    @Scheduled(cron = "0 15 3 * * *", zone = "UTC")
    @Transactional
    public void expire() { interests.expire(OffsetDateTime.now(ZoneOffset.UTC).minusDays(window)); }

    private void persist(UUID id, Weights weights) {
        interests.save(id, json.writeValueAsString(weights.categories()), json.writeValueAsString(weights.tags()));
        LOG.debug("interest profile updated categoryCount={} tagCount={}", weights.categories().size(), weights.tags().size());
    }
}
