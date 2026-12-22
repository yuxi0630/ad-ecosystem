package com.adecosystem.connection;

import jakarta.servlet.http.HttpSession;
import java.util.Map;
import java.util.UUID;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ad-platform")
public class MediaConnectionController {
    private final SiteConnection connection;

    public MediaConnectionController(SiteConnection connection) { this.connection = connection; }

    @GetMapping
    public ResponseEntity<Map<String, Boolean>> status() {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(Map.of("connected", connection.credential() != null));
    }

    // The media session binds the request to this browser. The approved publisher
    // account and exact registered callback are checked by the advertising platform.
    @PostMapping
    public ResponseEntity<Map<String, String>> start(HttpSession session) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(Map.of("authorizationUrl", connection.start(session, null)));
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(HttpSession session, @RequestParam UUID code, @RequestParam String state) {
        return ResponseEntity.status(HttpStatus.SEE_OTHER).cacheControl(CacheControl.noStore())
            .header("Referrer-Policy", "no-referrer").location(connection.complete(session, code, state)).build();
    }
}
