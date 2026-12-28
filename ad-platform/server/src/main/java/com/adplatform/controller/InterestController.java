package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.service.InterestService;
import jakarta.servlet.http.*;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
public class InterestController {
    record Browse(@NotNull UUID eventId, @NotNull UUID visitorId, @Positive long productId,
                  @NotNull OffsetDateTime timestamp, UUID accountSubject, @PositiveOrZero long consentVersion, @PositiveOrZero long accountConsentVersion,
                  @Pattern(regexp="BROWSE|FAVORITE") String eventType) {}
    record Favorite(@NotNull UUID eventId,@NotNull UUID accountSubject,@Positive long productId,@NotNull OffsetDateTime timestamp,
                    @Positive long accountConsentVersion,@Positive long stateVersion,@NotNull Boolean active) {}
    private final InterestService interests;
    private final SiteRequest requests;
    public InterestController(InterestService interests, SiteRequest requests) {
        this.interests = interests;
        this.requests = requests;
    }

    @PostMapping({"/api/site/events/browse", "/api/events/browse"})
    public ApiResult<?> browse(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, Browse.class);
        var input = verified.input();
        interests.record(verified.site(), input.eventId(), input.visitorId(), input.productId(),
            input.timestamp(), input.accountSubject(), input.consentVersion(), input.accountConsentVersion(), input.eventType());
        return ApiResult.success(null);
    }

    @GetMapping("/api/admin/interests")
    public ApiResult<?> list() { return ApiResult.success(interests.list()); }

    @PostMapping("/api/site/events/favorite")
    public ApiResult<?> favorite(HttpServletRequest request,HttpServletResponse response) throws IOException {
        var verified=requests.read(request,response,Favorite.class);var input=verified.input();
        interests.favorite(verified.site(),input.eventId(),input.accountSubject(),input.productId(),input.timestamp(),input.accountConsentVersion(),input.stateVersion(),input.active());
        return ApiResult.success(null);
    }

    @GetMapping("/api/admin/interests/{id}")
    public ApiResult<?> detail(@PathVariable UUID id) { return ApiResult.success(interests.detail(id)); }

    @PostMapping("/api/admin/interests/{id}/rebuild")
    public ApiResult<?> rebuild(@PathVariable UUID id) { return ApiResult.success(interests.rebuild(id)); }

    @DeleteMapping("/api/admin/interests/{id}")
    public ApiResult<?> clear(@PathVariable UUID id) { interests.clear(id); return ApiResult.success(null); }
}

