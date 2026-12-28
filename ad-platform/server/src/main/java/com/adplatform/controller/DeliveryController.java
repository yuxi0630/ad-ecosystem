package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.service.RecommendationService;
import com.adplatform.service.SlotService;
import jakarta.servlet.http.*;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class DeliveryController {
    public record AdRequest(@NotNull @Positive Long adSlotId, @NotBlank @Pattern(regexp="[a-z][a-z0-9-]{0,63}") String positionCode, @NotNull UUID siteCode,
                            @Size(max = 60) String contextCategory, UUID visitorId, UUID accountSubject,
                            @Size(max = 50) java.util.List<@NotNull @Positive Long> excludeAdIds) {}
    private final SiteRequest requests;
    private final RecommendationService recommendations;
    private final com.adplatform.service.MediaPositionService positions;

    public DeliveryController(SiteRequest requests, RecommendationService recommendations, com.adplatform.service.MediaPositionService positions) {
        this.requests = requests;
        this.recommendations = recommendations;
        this.positions = positions;
    }

    @PostMapping({"/site/ads/request", "/ads/request"})
    public ApiResult<?> request(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, AdRequest.class);
        var input = verified.input();
        if (!verified.site().siteId().equals(input.siteCode())) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.BAD_REQUEST, "媒体站点编码不匹配");
        }
        return ApiResult.success(recommendations.requestById(verified.site(), input.adSlotId(), input.positionCode(), input.contextCategory(),
            input.visitorId(), input.accountSubject(), input.excludeAdIds() == null ? java.util.Set.of() : java.util.Set.copyOf(input.excludeAdIds())));
    }

    @PostMapping("/site/ad-config")
    public ApiResult<?> config(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, java.util.Map.class);
        if (!"PUBLISHER".equals(verified.site().memberType())) {
            throw new org.springframework.web.server.ResponseStatusException(org.springframework.http.HttpStatus.FORBIDDEN, "仅媒体可读取展示位置");
        }
        return ApiResult.success(java.util.Map.of("siteCode", verified.site().siteId(), "positions", positions.configuration(verified.site().siteId())));
    }

}
