package com.ecommerce.controller;

import com.ecommerce.dto.ApiResult;
import com.ecommerce.service.PlatformClient;
import com.ecommerce.service.PlatformConnection;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import java.security.Principal;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/merchant/ad-platform")
public class PlatformConnectionController {
    private final PlatformConnection connection;
    private final PlatformClient platform;
    private final org.springframework.jdbc.core.JdbcTemplate db;

    public PlatformConnectionController(PlatformConnection connection, PlatformClient platform, org.springframework.jdbc.core.JdbcTemplate db) {
        this.connection = connection;
        this.platform = platform;
        this.db = db;
    }

    public record StartConnection(@Positive Long productId) {}

    @GetMapping
    public ResponseEntity<ApiResult<?>> status(Principal user) {
        boolean eligible = connection.isEligible(user.getName());
        String state = "INELIGIBLE";
        if (eligible) {
            boolean consent = Boolean.TRUE.equals(db.queryForObject("""
                SELECT EXISTS(SELECT 1 FROM media_registration_consents c
                JOIN website_administrators a ON a.user_id=c.administrator_id
                JOIN users u ON u.id=a.user_id WHERE u.login_enabled)
                """, Boolean.class));
            state = platform.hasActiveAuthorization() ? "CONNECTED"
                : connection.credential()!=null ? "RECONNECT_REQUIRED" : consent ? "SYNCING" : "REGISTRATION_REQUIRED";
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResult.success(Map.of(
            "eligible", eligible, "connected", state.equals("CONNECTED"), "state", state,
            "platformProductsUrl", connection.platformPublicUrl().resolve("/advertiser/products").toString())));
    }

    @PostMapping
    public ResponseEntity<ApiResult<?>> start(Principal user, HttpSession session,
                                             @Valid @RequestBody(required = false) StartConnection input) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(ApiResult.success(Map.of("authorizationUrl",
                connection.start(user.getName(), session, input == null ? null : input.productId()))));
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(Principal user, HttpSession session, @RequestParam UUID code, @RequestParam String state) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).cacheControl(CacheControl.noStore())
            .header("Referrer-Policy", "no-referrer").location(connection.complete(user.getName(), session, code, state)).build();
    }
}
