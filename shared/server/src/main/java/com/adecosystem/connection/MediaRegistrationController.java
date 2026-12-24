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
