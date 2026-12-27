package com.ecommerce.controller;

import com.ecommerce.dto.ApiResult;
import com.ecommerce.service.BrowseService;
import java.security.Principal;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/events/browse")
public class BrowseController {
    public record Event(@Positive long productId, @NotNull UUID eventId, @NotNull OffsetDateTime timestamp, @PositiveOrZero long consentVersion, @PositiveOrZero long accountConsentVersion) {}
    private final BrowseService service;
    public BrowseController(BrowseService service) {
        this.service = service;
    }

    @PostMapping
    public ApiResult<?> collect(@CookieValue(name = VisitorController.COOKIE, required = false) String cookie,
                                @Valid @RequestBody Event event, Principal principal) {
        var username = principal == null ? null : principal.getName();
        service.collect(VisitorController.cookieId(cookie), event.productId(), event.eventId(), event.timestamp(), username, event.consentVersion(), event.accountConsentVersion());
        return ApiResult.success(null);
    }
}

