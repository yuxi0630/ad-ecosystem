package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.dao.DeliveryDao.Candidate;
import com.adplatform.model.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import org.slf4j.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class RecommendationService {
    public record Match(UUID deliveryId, long adId, String title, String description, String imageUrl, String targetUrl, String slotCode, String slotSize) {}
    private record WeightedBrowse(BrowseEvent event, Set<String> tags, double weight) {}
    private record Ranked(Candidate ad, double relevance, double interest, double commercial) {
        double score(double alpha, double beta, double gamma, double maxCommercial) {
            return alpha * relevance + beta * interest + gamma * (maxCommercial == 0 ? 0 : commercial / maxCommercial);
        }
    }
    private static final Logger LOG = LoggerFactory.getLogger(RecommendationService.class);
    private static final double TAG_MATCH_WEIGHT = 0.5;
    private static final double CATEGORY_INTEREST_SHARE = 0.25;
    private final DeliveryDao dao;
    private final IdentityDao identities;
    private final AccountContactDao contacts;
    private final InterestService interests;
    private final double threshold, alpha, beta, gamma;
    private final BigDecimal share;

    public RecommendationService(DeliveryDao dao, IdentityDao identities, AccountContactDao contacts, InterestService interests,
        @Value("${app.recommendation.jaccard-threshold:0.2}") double threshold,
        @Value("${app.recommendation.relevance-weight:0.4}") double alpha,
        @Value("${app.recommendation.interest-weight:0.4}") double beta,
        @Value("${app.recommendation.commercial-weight:0.2}") double gamma,
        @Value("${app.billing.media-share:0.70}") BigDecimal share) {
        if (!betweenZeroAndOne(threshold) || !betweenZeroAndOne(alpha) || !betweenZeroAndOne(beta)
                || !betweenZeroAndOne(gamma) || Math.abs(alpha + beta + gamma - 1) > 0.00001
                || share.compareTo(BigDecimal.ZERO) < 0 || share.compareTo(BigDecimal.ONE) > 0 || share.scale() > 4) {
            throw new IllegalArgumentException("Invalid recommendation or revenue settings");
        }
        this.dao = dao;
        this.identities = identities;
        this.contacts = contacts;
        this.interests = interests;
        this.threshold = threshold;
        this.alpha = alpha;
        this.beta = beta;
        this.gamma = gamma;
        this.share = share;
    }

    @Transactional
    public Match request(SignedSite site, String slotCode, String context, UUID localVisitor, UUID accountSubject, Set<Long> excludeAdIds) {
        if (!site.memberType().equals("PUBLISHER")) throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅媒体可请求广告");
        var slot = dao.slot(site.siteId(), slotCode);
        return deliver(site,slot,localVisitor,accountSubject,excludeAdIds);
    }

    @Transactional
    public Match requestById(SignedSite site,long adSlotId,String positionCode,String context,UUID localVisitor,UUID accountSubject,Set<Long> excludeAdIds) {
        if (!site.memberType().equals("PUBLISHER")) throw new ResponseStatusException(HttpStatus.FORBIDDEN,"仅媒体可请求广告");
        var slot=dao.activeSlot(site.siteId(),adSlotId);
        if(slot==null || !slot.code().equals(positionCode)) return null;
        return deliver(site,slot,localVisitor,accountSubject,excludeAdIds);
    }

    private Match deliver(SignedSite site,AdSlot slot,UUID localVisitor,UUID accountSubject,Set<Long> excludeAdIds) {
        long started = System.nanoTime();
        if (slot == null) return null;
        var now = OffsetDateTime.now();
        boolean consented = identities.lockConsented(site.siteId(), localVisitor);
        UUID visitor = consented ? identities.resolve(site.siteId(), localVisitor) : null;
        UUID linked = accountSubject == null ? null : contacts.linkedProfile(site.siteId(), accountSubject);
        UUID profileId = linked == null ? visitor : linked;
        var profile = interests.profile(profileId, now);
        if (linked != null && profile.history().stream().noneMatch(event -> !"FAVORITE".equals(event.eventType()) || event.active())) {
            profileId = visitor;
            profile = interests.profile(visitor, now);
        }
        var history = profile.history().stream()
            .filter(event -> !"FAVORITE".equals(event.eventType()) || event.active())
            .map(event -> new WeightedBrowse(event, Set.copyOf(event.tags()), interests.browseWeight(event, now)))
            .toList();
        var eligible = dao.eligible(now, slot).stream().filter(ad -> !excludeAdIds.contains(ad.id())).toList();
        List<Ranked> recalled = new ArrayList<>();
        int exact = 0;
        int tags = 0;
        for (var ad : eligible) {
            double relevance = 0;
            double weightedViews = 0;
            boolean productMatch = false;
            boolean tagMatch = false;
            for (var browse : history) {
                var event = browse.event();
                boolean sameProduct = ad.siteId().equals(event.siteId()) && ad.productId() == event.productId();
                double similarity = jaccard(ad.tags(), browse.tags());
                boolean similarTags = similarity > 0 && similarity >= threshold;
                productMatch |= sameProduct;
                tagMatch |= similarTags;
                double matchWeight = sameProduct ? 1 : similarTags ? TAG_MATCH_WEIGHT * similarity : 0;
                double signal = matchWeight * browse.weight();
                relevance = Math.max(relevance, signal);
                weightedViews += signal;
            }
            if (productMatch) exact++;
            if (tagMatch) tags++;
            double categoryInterest = profile.weights().categories().getOrDefault(ad.category(), 0.0);
            if (productMatch || tagMatch || categoryInterest > 0) {
                double productInterest = -Math.expm1(-weightedViews);
                double interest = (1 - CATEGORY_INTEREST_SHARE) * productInterest + CATEGORY_INTEREST_SHARE * categoryInterest;
                recalled.add(new Ranked(ad, relevance, interest, commercial(ad)));
            }
        }
        boolean fallback = recalled.isEmpty();
        Candidate ad;
        if (fallback) {
            ad = eligible.isEmpty() ? null : popularOrRandomAd(eligible);
        } else {
            double max = recalled.stream().mapToDouble(Ranked::commercial).max().orElse(0);
            var ranking = Comparator.comparingDouble((Ranked item) -> item.score(alpha, beta, gamma, max)).reversed()
                .thenComparingLong(item -> item.ad().id());
            ad = recalled.stream().min(ranking).orElseThrow().ad();
        }
        LOG.info("recommendation eligible={} exact={} tags={} candidates={} fallback={} ad={} elapsedMs={}",
            eligible.size(), exact, tags, fallback ? eligible.size() : recalled.size(), fallback, ad == null ? null : ad.id(),
            (System.nanoTime()-started)/1_000_000);
        if (ad == null) return null;
        UUID delivery = UUID.randomUUID();
        dao.delivered(delivery, ad, slot, profileId, share);
        LOG.info("ad delivery={} ad={} slot={}", delivery, ad.id(), slot.id());
        return new Match(delivery, ad.id(), ad.title(), ad.description(), ad.imageUrl(), ad.targetUrl(), slot.code(), slot.size());
    }

    protected Candidate randomAd(List<Candidate> eligible) {
        return eligible.get(java.util.concurrent.ThreadLocalRandom.current().nextInt(eligible.size()));
    }

    private Candidate popularOrRandomAd(List<Candidate> eligible) {
        // Popularity uses observed engagement; ties and cold inventory stay randomized.
        var ranking = Comparator.comparingLong(Candidate::clicks).thenComparingLong(Candidate::impressions);
        var hottest = eligible.stream().max(ranking).orElseThrow();
        if (hottest.clicks() == 0 && hottest.impressions() == 0) return randomAd(eligible);
        return randomAd(eligible.stream().filter(ad -> ranking.compare(ad,hottest) == 0).toList());
    }

    static double jaccard(Set<String> a, Set<String> b) {
        long intersection = a.stream().filter(b::contains).count();
        long union = (long) a.size() + b.size() - intersection;
        return union == 0 ? 0 : (double) intersection / union;
    }

    private static double commercial(Candidate ad) {
        if (ad.billingType().equals("CPM")) return ad.unitPrice().doubleValue();
        double ctr = (ad.clicks() + 2.0) / (ad.impressions() + 100.0);
        return ctr * ad.unitPrice().doubleValue() * 1000;
    }

    private static boolean betweenZeroAndOne(double input) { return input >= 0 && input <= 1; }
}

