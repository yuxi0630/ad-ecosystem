package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.service.SiteConnectionService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.security.Principal;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class SiteConnectionController {
    private static final String TOKEN = "[A-Za-z0-9_-]{43}";
    private final SiteConnectionService connections;
    private final SiteRequest siteRequests;

    public SiteConnectionController(SiteConnectionService connections, SiteRequest siteRequests) {
        this.connections = connections;
        this.siteRequests = siteRequests;
    }

    public record Authorization(@NotNull @Size(max = 600) String callback,
                                @NotNull @Pattern(regexp = TOKEN) String state,
                                @NotNull @Pattern(regexp = TOKEN) String challenge) {}
    public record Exchange(@NotNull UUID code, @NotNull @Size(max = 600) String callback,
                           @NotNull @Pattern(regexp = TOKEN) String verifier) {}
    public record StatusCheck() {}

    @GetMapping("/api/advertiser/product-connection")
    public ResponseEntity<ApiResult<?>> productConnection(Principal user) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(ApiResult.success(connections.productConnection(user.getName())));
    }

    @GetMapping("/api/merchant-connection")
    public ApiResult<?> preview(Principal user, @RequestParam String callback) {
        return ApiResult.success(connections.preview(user.getName(), callback));
    }

    @PostMapping("/api/merchant-connection")
    public ResponseEntity<ApiResult<?>> authorize(Principal user, @Valid @RequestBody Authorization input) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(ApiResult.success(Map.of("callbackUrl",
                connections.authorize(user.getName(), input.callback(), input.state(), input.challenge()))));
    }

    @PostMapping("/api/site/merchant-connection/exchange")
    public ResponseEntity<ApiResult<?>> exchange(@Valid @RequestBody Exchange input) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(ApiResult.success(connections.exchange(input.code(), input.callback(), input.verifier())));
    }

    @PostMapping("/api/site/merchant-connection/status")
    public ResponseEntity<ApiResult<?>> status(HttpServletRequest request, HttpServletResponse response) throws IOException {
        var site = siteRequests.read(request, response, StatusCheck.class).site();
        if (!"ADVERTISER".equals(site.memberType())) {
            throw new ResponseStatusException(HttpStatus.FORBIDDEN, "仅商城投放商可以验证连接");
        }
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResult.success(Map.of("active", true)));
    }
}
