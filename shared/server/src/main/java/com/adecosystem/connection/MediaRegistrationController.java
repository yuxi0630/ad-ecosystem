package com.adecosystem.connection;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.security.Principal;
import java.util.*;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/publisher-authorization")
public class MediaRegistrationController {
    private final MediaRegistrationAuthorization service;
    public MediaRegistrationController(MediaRegistrationAuthorization service) {this.service=service;}
    public record Decision(@NotNull UUID request,@NotNull Boolean approved) {}
    public record Redemption(@NotNull UUID request,@NotNull UUID code) {}
    public record CredentialDelivery(@NotNull UUID request,
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=100) String token,
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=100) String apiKey,
        @jakarta.validation.constraints.NotBlank @jakarta.validation.constraints.Size(max=100) String apiSecret,
        @NotNull java.time.Instant version) {
        @Override public String toString() { return "CredentialDelivery[redacted]"; }
    }

    @PostMapping("/credentials")
    public ResponseEntity<Void> receive(@Valid @RequestBody CredentialDelivery input) throws java.io.IOException {
        service.receive(input);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    @GetMapping
    public ResponseEntity<Map<String,Object>> preview(@RequestParam UUID request,Principal principal) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("code","SUCCESS","data",service.preview(request,principal)));
    }
    @PostMapping
    public ResponseEntity<Map<String,Object>> decide(@Valid @RequestBody Decision input,Principal principal) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("code","SUCCESS","data",service.decide(input.request(),input.approved(),principal)));
    }
    @PostMapping("/exchange")
    public ResponseEntity<Map<String,Object>> exchange(@Valid @RequestBody Redemption input) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(Map.of("code","SUCCESS","data",service.exchange(input.request(),input.code())));
    }
}
