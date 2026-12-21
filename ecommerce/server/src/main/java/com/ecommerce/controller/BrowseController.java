package com.ecommerce.controller;

import com.ecommerce.dto.ApiResult;
import com.ecommerce.dao.UserDao;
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
    public record Event(@Positive long productId, @NotNull UUID eventId, @NotNull OffsetDateTime timestamp) {}
    private final BrowseService service;
    private final UserDao users;
    public BrowseController(BrowseService service, UserDao users) {
        this.service = service;
        this.users = users;
    }

    @PostMapping
    public ApiResult<?> collect(@CookieValue(name = VisitorController.COOKIE, required = false) String cookie,
                                @Valid @RequestBody Event event, Principal principal) {
        var account = principal == null ? null : users.advertisingSubject(principal.getName());
        service.collect(VisitorController.cookieId(cookie), event.productId(), event.eventId(), event.timestamp(), account);
        return ApiResult.success(null);
    }
}

