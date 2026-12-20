package com.socialmedia.controller;

import com.socialmedia.dto.ApiResult;
import com.socialmedia.service.VisitorService;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.time.Duration;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/identity")
public class VisitorController {
    public static final String COOKIE = "SOCIAL_MEDIA_VISITOR";
    public record Preference(@NotBlank @Pattern(regexp = "granted|denied") String choice,
                             @NotBlank @Size(max = 2048) String returnPath) {}
    public record Consent(String choice, String syncUrl) {}
    private final VisitorService service;
    private final boolean secure;

    public VisitorController(VisitorService service, @Value("${SOCIAL_MEDIA_COOKIE_SECURE:false}") boolean secure) {
        this.service = service;
        this.secure = secure;
    }

    @GetMapping("/consent")
    public ApiResult<Consent> read(@CookieValue(name = COOKIE, required = false) String cookie) {
        return ApiResult.success(new Consent(service.consent(cookieId(cookie)), null));
    }

    @PostMapping("/consent")
    public ApiResult<Consent> update(@CookieValue(name = COOKIE, required = false) String cookie,
                                     @Valid @RequestBody Preference preference, HttpServletResponse response) {
        UUID id = cookieId(cookie);
        if ("unset".equals(service.consent(id))) id = UUID.randomUUID();
        String url = service.set(id, preference.choice(), preference.returnPath());
        var visitor = ResponseCookie.from(COOKIE, id.toString()).path("/api").sameSite("Lax")
            .httpOnly(true).secure(secure).maxAge(Duration.ofDays(30)).build();
        response.addHeader(HttpHeaders.SET_COOKIE, visitor.toString());
        return ApiResult.success(new Consent(preference.choice(), url));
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

