package com.socialmedia.controller;

import com.socialmedia.dto.ApiResult;
import com.socialmedia.dao.SocialDao;
import com.socialmedia.service.MediaAdService;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.OffsetDateTime;
import java.security.Principal;
import java.util.UUID;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class MediaAdController {
    public record Event(@NotNull UUID eventId, @NotNull UUID deliveryId, @NotNull OffsetDateTime timestamp) {}
    private final MediaAdService service;
    private final SocialDao users;
    public MediaAdController(MediaAdService service, SocialDao users) {
        this.service = service;
        this.users = users;
    }

    @GetMapping("/ad")
    public ApiResult<?> ad(HttpServletRequest request, @CookieValue(name = VisitorController.COOKIE, required = false) String cookie,
                           @RequestParam(defaultValue = "feed") String slot,
                           @RequestParam(defaultValue = "") String contextCategory, Principal principal) {
        var account = principal == null ? null : users.advertisingSubject(principal.getName());
        return ApiResult.success(service.request(viewer(request.getSession(), true), VisitorController.cookieId(cookie),
            account, slot, contextCategory));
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
