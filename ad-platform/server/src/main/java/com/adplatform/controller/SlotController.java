package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.service.SlotService;
import java.util.UUID;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.*;

/** Management endpoints for media positions and their bound slots. */
@RestController
@RequestMapping("/api")
public class SlotController {
    private final SlotService slots;
    public SlotController(SlotService slots) { this.slots = slots; }

    @GetMapping("/ad-positions")
    public ApiResult<?> positions(Authentication authentication, @RequestParam(required = false) UUID siteId) {
        return ApiResult.success(slots.positions(authentication.getName(), admin(authentication), siteId));
    }

    @GetMapping("/ad-slots")
    public ApiResult<?> list(Authentication authentication) {
        return ApiResult.success(slots.list(authentication.getName(), admin(authentication)));
    }

    @PostMapping("/ad-slots")
    public ApiResult<?> create(Authentication authentication, @RequestBody SlotService.Input input) {
        return ApiResult.success(slots.save(authentication.getName(), admin(authentication), null, input));
    }

    @PutMapping("/ad-slots/{id}")
    public ApiResult<?> update(Authentication authentication, @PathVariable long id, @RequestBody SlotService.Input input) {
        return ApiResult.success(slots.save(authentication.getName(), admin(authentication), id, input));
    }

    @DeleteMapping("/ad-slots/{id}")
    public ApiResult<?> delete(Authentication authentication, @PathVariable long id) {
        slots.delete(authentication.getName(), admin(authentication), id);
        return ApiResult.success(null);
    }

    private static boolean admin(Authentication authentication) {
        return authentication.getAuthorities().stream().anyMatch(role -> role.getAuthority().equals("ROLE_ADMIN"));
    }
}
