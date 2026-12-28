package com.socialmedia.controller;

import com.socialmedia.dto.ApiResult;
import com.socialmedia.service.MediaAdService;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.security.Principal;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;

@RestController
@RequestMapping("/api")
public class MediaAdController {
    public record Event(@NotNull UUID eventId, @NotNull UUID deliveryId, @NotNull OffsetDateTime timestamp) {}
    private final MediaAdService service;
    public MediaAdController(MediaAdService service) {
        this.service = service;
    }

    @GetMapping("/ad-config")
    public ResponseEntity<ApiResult<?>> config() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResult.success(service.configuration()));
    }

    @GetMapping("/ad")
    public ResponseEntity<ApiResult<?>> ad(HttpServletRequest request, @CookieValue(name = VisitorController.COOKIE, required = false) String cookie,
                           @RequestParam UUID siteCode, @RequestParam String positionCode, @RequestParam long adSlotId,
                           @RequestParam(defaultValue = "") String contextCategory,
                           @RequestParam(required = false) java.util.List<Long> excludeAdIds, Principal principal) {
        var username = principal == null ? null : principal.getName();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResult.success(service.request(viewer(request.getSession(), true), VisitorController.cookieId(cookie),
            username, siteCode, positionCode, adSlotId, contextCategory, excludeAdIds)));
    }

    @PostMapping("/events/impression")
    public ApiResult<?> impression(HttpServletRequest request, @Valid @RequestBody Event event) {
        return ApiResult.success(service.forward(viewer(request.getSession(false), false), "impression", event.eventId(), event.deliveryId(), event.timestamp()));
    }

    @PostMapping("/events/click")
    public ApiResult<?> click(HttpServletRequest request, @Valid @RequestBody Event event) {
        return ApiResult.success(service.forward(viewer(request.getSession(false), false), "click", event.eventId(), event.deliveryId(), event.timestamp()));
    }
    private static UUID viewer(HttpSession session, boolean create) {
        if (session == null) return null;
        synchronized (session) {
            var id = (UUID) session.getAttribute("adViewer");
            if (id == null && create) {
                id = UUID.randomUUID();
                session.setAttribute("adViewer", id);
            }
            return id;
        }
    }
}
