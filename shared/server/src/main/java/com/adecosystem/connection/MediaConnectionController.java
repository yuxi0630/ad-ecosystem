package com.adecosystem.connection;

import jakarta.servlet.http.HttpSession;
import java.util.Map;
import java.util.UUID;
import java.security.Principal;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/ad-platform")
public class MediaConnectionController {
    private final SiteConnection connection;
    private final MediaConnectionAccess access;
    private static final String OWNER = MediaConnectionController.class.getName() + ".owner";
    private static final String INTENT = MediaConnectionController.class.getName() + ".intent";

    public MediaConnectionController(SiteConnection connection, MediaConnectionAccess access) {
        this.connection = connection;
        this.access = access;
    }

    @GetMapping
    public ResponseEntity<Map<String, Boolean>> status(Principal principal) {
        access.requireAdministrator(principal);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(Map.of("connected", connection.credential() != null));
    }

    @GetMapping("/authorization")
    public ResponseEntity<Map<String,Object>> authorization(Principal principal) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of(
            "websiteUrl",connection.siteUrl().toString(),"isAdministrator",access.isAdministrator(principal),
            "signedIn",principal!=null,"username",principal==null?"":principal.getName(),
            "cancelUrl",connection.platformPublicUrl().resolve("/publisher/slots").toString()));
    }

    // Both the media administrator and the registered platform owner must authorize.
    @PostMapping
    public ResponseEntity<Map<String, String>> start(HttpSession session, Principal principal, @RequestParam(required=false) String intent) {
        access.requireAdministrator(principal);
        if ("create-slot".equals(intent)) session.setAttribute(INTENT,intent);
        else session.removeAttribute(INTENT);
        session.setAttribute(OWNER, principal.getName());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
            .body(Map.of("authorizationUrl", connection.start(session, null)));
    }

    @GetMapping("/callback")
    public ResponseEntity<Void> callback(HttpSession session, Principal principal, @RequestParam UUID code, @RequestParam String state) {
        access.requireAdministrator(principal);
        if (!principal.getName().equals(session.getAttribute(OWNER))) {
            throw new org.springframework.web.server.ResponseStatusException(HttpStatus.FORBIDDEN, "请使用发起连接的管理员账号完成授权");
        }
        session.removeAttribute(OWNER);
        var target = connection.complete(session, code, state);
        Object intent = session.getAttribute(INTENT);
        session.removeAttribute(INTENT);
        if ("create-slot".equals(intent) && "adConnection=connected".equals(target.getQuery())) {
            target = connection.platformPublicUrl().resolve("/publisher/slots?create=1");
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).cacheControl(CacheControl.noStore())
            .header("Referrer-Policy", "no-referrer").location(target).build();
    }
}
