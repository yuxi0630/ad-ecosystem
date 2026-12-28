package com.adplatform.service;

import com.adplatform.dao.*;
import com.adplatform.model.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import org.junit.jupiter.api.Test;
import static org.junit.jupiter.api.Assertions.*;

class RecommendationDeduplicationTest {
    final UUID site = UUID.randomUUID();
    int deliveries;
    int randomSelections;
    List<Long> randomPool = List.of();
    List<BrowseEvent> history = List.of(new BrowseEvent(site, 1, "科技", List.of(), OffsetDateTime.now()));
    Map<String, Double> categories = Map.of();
    long firstClicks, secondClicks, firstImpressions, secondImpressions;
    final DeliveryDao dao = new DeliveryDao(null) {
        @Override public AdSlot slot(UUID site, String code) {
            return new AdSlot(1, site, code, "广告位", "信息流", "600×300", "ACTIVE");
        }
        @Override public List<Candidate> eligible(OffsetDateTime now, AdSlot slot) {
            return List.of(candidate(1), candidate(2));
        }
        @Override public void delivered(UUID delivery, Candidate ad, AdSlot slot, UUID visitor, BigDecimal share) { deliveries++; }
    };
    final IdentityDao identities = new IdentityDao(null) {
        @Override public UUID resolve(UUID site, UUID visitor) { return null; }
    };
    final InterestService interests = new InterestService(null, null, null, null, null, 2, 30) {
        @Override public Profile profile(UUID visitor, OffsetDateTime now) {
            return new Profile(history, new Weights(categories, Map.of()));
        }
    };
    final RecommendationService service = new RecommendationService(dao, identities, null, interests,
        .2, .4, .4, .2, new BigDecimal("0.70")) {
        @Override protected DeliveryDao.Candidate randomAd(List<DeliveryDao.Candidate> eligible) {
            randomSelections++;
            randomPool = eligible.stream().map(DeliveryDao.Candidate::id).toList();
            return eligible.getLast();
        }
    };

    DeliveryDao.Candidate candidate(long id) {
        return new DeliveryDao.Candidate(id, site, id, "广告", "介绍", "/image.jpg", "https://shop.example/item",
            id == 1 ? "科技" : "生活", id == 1 ? Set.of() : Set.of("家居"), "CPM", id == 1 ? BigDecimal.TEN : BigDecimal.ONE,
            id == 1 ? firstImpressions : secondImpressions, id == 1 ? firstClicks : secondClicks);
    }

    RecommendationService.Match request(Set<Long> excluded) {
        return service.request(new SignedSite(1, site, "PUBLISHER", "http://localhost:3003"),
            "feed", "科技", null, null, excluded);
    }

    @Test void selectsAnotherAdWhenHighestRankedAdIsAlreadyShown() {
        assertEquals(1, request(Set.of()).adId());
        assertEquals(0, randomSelections);
        assertEquals(2, request(Set.of(1L)).adId());
        assertEquals(List.of(2L), randomPool);
        assertEquals(2, deliveries);
    }

    @Test void noDeliveryIsCreatedWhenAllAdsAreAlreadyShown() {
        assertNull(request(Set.of(1L, 2L)));
        assertEquals(0, deliveries);
    }

    @Test void unrelatedExcludedIdsDoNotBlockAvailableAds() {
        assertEquals(1, request(Set.of(99L)).adId());
    }

    @Test void noHistoryUsesRandomInventoryInsteadOfContextPriceOrIdRanking() {
        history = List.of();
        assertEquals(2, request(Set.of()).adId());
        assertEquals(List.of(1L, 2L), randomPool);
        assertEquals(1, randomSelections);
        assertEquals(1, request(Set.of(2L)).adId());
        assertEquals(List.of(1L), randomPool);
        assertNull(request(Set.of(1L, 2L)));
        assertEquals(2, randomSelections);
    }

    @Test void categoryInterestIsSelectedBeforeRandomInventory() {
        history = List.of();
        categories = Map.of("生活", 1.0);
        assertEquals(2, request(Set.of()).adId());
        assertEquals(0, randomSelections);
        assertEquals(1, request(Set.of(2L)).adId());
        assertEquals(1, randomSelections);
    }

    @Test void relatedTagsAreSelectedBeforeRandomInventory() {
        history = List.of(new BrowseEvent(UUID.randomUUID(), 99, "其他", List.of("家居"), OffsetDateTime.now()));
        assertEquals(2, request(Set.of()).adId());
        assertEquals(0, randomSelections);
    }

    @Test void noInterestPrioritizesPopularAdsBeforeRandomColdInventory() {
        history = List.of();
        firstClicks = 3;
        secondImpressions = 100;
        assertEquals(1,request(Set.of()).adId());
        assertEquals(List.of(1L),randomPool);
        assertEquals(2,request(Set.of(1L)).adId());
        assertEquals(List.of(2L),randomPool);
    }

    @Test void popularityUsesImpressionsToBreakClickTiesAndRandomizesEqualPopularity() {
        history = List.of();
        firstImpressions = 10;
        assertEquals(1,request(Set.of()).adId());
        secondImpressions = 10;
        assertEquals(2,request(Set.of()).adId());
        assertEquals(List.of(1L,2L),randomPool);
    }

    @Test void personalInterestStillWinsOverPopularInventory() {
        secondClicks = 100;
        assertEquals(1,request(Set.of()).adId());
        assertEquals(0,randomSelections);
    }
}
