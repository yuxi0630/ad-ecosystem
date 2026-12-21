package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.service.IdentityService;
import jakarta.servlet.http.*;
import jakarta.validation.constraints.NotNull;
import java.io.IOException;
import java.time.Duration;
import java.util.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class IdentityController {
    record SyncStart(@NotNull UUID visitorId, @NotNull UUID state) {}
    record Claim(@NotNull UUID visitorId, @NotNull UUID state, @NotNull UUID code) {}
    record Revoke(@NotNull UUID visitorId) {}
    private final IdentityService service;
    private final SiteRequest requests;
    private final boolean secure;
    public IdentityController(IdentityService service, SiteRequest requests,
                              @Value("${AD_PLATFORM_COOKIE_SECURE:false}") boolean secure) {
        this.service = service;
        this.requests = requests;
        this.secure = secure;
    }

    @PostMapping("/site/identity/start")
    public ApiResult<?> start(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, SyncStart.class);
        var input = verified.input();
        return ApiResult.success(Map.of("ticket", service.start(verified.site(), input.visitorId(), input.state())));
    }

    @GetMapping("/identity/sync")
    public ResponseEntity<?> browser(@RequestParam UUID ticket,
                                     @CookieValue(name = "AD_PLATFORM_VISITOR", required = false) String cookie) {
        UUID visitor = null;
        if (cookie != null) {
            try { visitor = UUID.fromString(cookie); } catch (IllegalArgumentException ignored) { /* replace invalid cookie */ }
        }
        var redirect = service.browser(ticket, visitor);
        var value = ResponseCookie.from("AD_PLATFORM_VISITOR", redirect.visitor().toString())
            .path("/api/identity").sameSite("Lax").secure(secure).httpOnly(true).maxAge(Duration.ofDays(30)).build();
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(redirect.callback())
            .header(HttpHeaders.SET_COOKIE, value.toString()).header("Referrer-Policy", "no-referrer")
            .cacheControl(CacheControl.noStore()).build();
    }

    @PostMapping("/site/identity/claim")
    public ApiResult<?> claim(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, Claim.class);
        var input = verified.input();
        service.claim(verified.site(), input.visitorId(), input.state(), input.code());
        return ApiResult.success(null);
    }

    @PostMapping("/site/identity/revoke")
    public ApiResult<?> revoke(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var verified = requests.read(request, response, Revoke.class);
        service.revoke(verified.site(), verified.input().visitorId());
        return ApiResult.success(null);
    }

}

