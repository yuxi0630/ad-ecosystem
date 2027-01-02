package com.socialmedia.controller;

import com.socialmedia.dto.ApiResult;
import com.socialmedia.service.VisitorService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.security.Principal;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/identity")
public class VisitorController {
    public static final String COOKIE = "SOCIAL_MEDIA_VISITOR";
    public record Preference(@NotNull @Pattern(regexp = "granted|denied") String choice, @NotBlank @Size(max = 2048) String returnPath) {}
    public record Consent(String choice, String syncUrl, boolean needsSync, boolean synced, boolean pending, long version, boolean accountAllowed, long accountVersion, boolean accountPending, boolean connectionReady) {}
    private final VisitorService service;
    private final com.socialmedia.dao.SocialDao users;
    private final boolean secure;

    public VisitorController(VisitorService service, com.socialmedia.dao.SocialDao users, @Value("${SOCIAL_MEDIA_COOKIE_SECURE:false}") boolean secure) {
        this.service = service;
        this.users = users;
        this.secure = secure;
    }

    @GetMapping("/consent")
    public ApiResult<Consent> read(@CookieValue(name = COOKIE, required = false) String cookie, Principal principal, HttpServletResponse response) {
        response.setHeader("Cache-Control", "no-store");
        UUID id = cookieId(cookie);
        if (id == null) id = UUID.randomUUID();
        service.ensureVisitor(id);
        var visitor = ResponseCookie.from(COOKIE,id.toString()).path("/api").sameSite("Lax")
            .httpOnly(true).secure(secure).maxAge(Duration.ofDays(30)).build();
        response.addHeader(HttpHeaders.SET_COOKIE,visitor.toString());
        var preference = service.preference(id);
        var authorization = users.advertisingAuthorization(principal == null ? null : principal.getName());
        return ApiResult.success(new Consent(preference.consent(), null, principal == null && preference.needsSync(), preference.synced(), preference.pending(), preference.version(), authorization.allowed(), authorization.version(), authorization.pending(), service.connectionReady()));
    }

    @PostMapping("/consent")
    public ApiResult<Consent> update(@CookieValue(name = COOKIE, required = false) String cookie,
                                     @Valid @RequestBody Preference preference, HttpServletResponse response, Principal principal) {
        response.setHeader("Cache-Control", "no-store");
        UUID id = cookieId(cookie);
        if (id == null) id = UUID.randomUUID();
        UUID account = null;
        service.choose(id, preference.choice(), account);
        String url = "granted".equals(preference.choice()) && principal == null ? service.start(id, preference.returnPath()) : null;
        var visitor = ResponseCookie.from(COOKIE, id.toString()).path("/api").sameSite("Lax")
            .httpOnly(true).secure(secure).maxAge(Duration.ofDays(30)).build();
        response.addHeader(HttpHeaders.SET_COOKIE, visitor.toString());
        var saved = service.preference(id);
        var authorization = users.advertisingAuthorization(principal == null ? null : principal.getName());
        return ApiResult.success(new Consent(saved.consent(), url, principal == null && saved.needsSync(), saved.synced(), saved.pending(), saved.version(), authorization.allowed(), authorization.version(), authorization.pending(), service.connectionReady()));
    }

    public record Recheck(@NotBlank @Size(max=2048) String returnPath) {}
    @PostMapping("/revalidate")
    public ApiResult<?> revalidate(@CookieValue(name=COOKIE,required=false) String cookie,
            @Valid @RequestBody Recheck input,HttpServletResponse response) {
        response.setHeader("Cache-Control","no-store");
        return ApiResult.success(java.util.Collections.singletonMap("syncUrl",service.recheck(cookieId(cookie),input.returnPath())));
    }
    @GetMapping("/callback")
    public ResponseEntity<?> callback(@CookieValue(name = COOKIE, required = false) String cookie,
                                      @RequestParam UUID state, @RequestParam UUID code) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(service.callback(cookieId(cookie), state, code))
            .header("Referrer-Policy", "no-referrer").cacheControl(CacheControl.noStore()).build();
    }

    public static UUID cookieId(String cookie) {
        if (cookie == null) return null;
        try { return UUID.fromString(cookie); } catch (IllegalArgumentException e) { return null; }
    }
}

