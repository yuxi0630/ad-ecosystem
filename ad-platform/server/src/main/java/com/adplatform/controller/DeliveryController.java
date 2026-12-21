package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.service.*;
import jakarta.servlet.http.*;
import jakarta.validation.constraints.*;
import java.io.IOException;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class DeliveryController {
    public record AdRequest(@NotBlank @Pattern(regexp = "banner|sidebar|feed") String slot,
                            @Size(max = 60) String contextCategory, UUID visitorId, UUID accountSubject) {}
    private final SiteRequest requests;
    private final RecommendationService recommendations;
    private final SlotService slots;

    public DeliveryController(SiteRequest requests, RecommendationService recommendations, SlotService slots) {
        this.requests = requests;
        this.recommendations = recommendations;
        this.slots = slots;
    }

    @PostMapping({"/site/ads/request", "/ads/request"})
    public ApiResult<?> request(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, AdRequest.class);
        var input = verified.input();
        return ApiResult.success(recommendations.request(verified.site(), input.slot(), input.contextCategory(),
            input.visitorId(), input.accountSubject()));
    }

    @GetMapping("/ad-slots")
    public ApiResult<?> list(Authentication authentication) {
        return ApiResult.success(slots.list(authentication.getName(), admin(authentication)));
    }

    @PostMapping("/ad-slots")
    public ApiResult<?> create(Authentication authentication, @RequestBody SlotService.Input input) {
        return ApiResult.success(slots.save(authentication.getName(), admin(authentication), null, input));
    }

    @PutMapping("/ad-slots/{id}")
    public ApiResult<?> update(Authentication authentication, @PathVariable long id, @RequestBody SlotService.Input input) {
        return ApiResult.success(slots.save(authentication.getName(), admin(authentication), id, input));
    }

    private static boolean admin(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(role -> role.getAuthority().equals("ROLE_ADMIN"));
    }
}

