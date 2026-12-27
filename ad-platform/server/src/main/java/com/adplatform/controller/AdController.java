package com.adplatform.controller;

import com.adplatform.dto.ApiResult;
import com.adplatform.dto.AdRequests.*;
import com.adplatform.service.AdService;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class AdController {
    private final AdService service;
    public AdController(AdService service) { this.service = service; }

    @GetMapping("/admin/ads")
    public ApiResult<?> all() { return ApiResult.success(service.all()); }

    @GetMapping("/ads")
    public ApiResult<?> list(Principal user) { return ApiResult.success(service.own(user.getName())); }

    @GetMapping("/ads/{id}")
    public ApiResult<?> read(Principal user, @PathVariable long id) { return ApiResult.success(service.detail(user.getName(), id)); }

    @PostMapping("/ads")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<?> create(Principal user, @Valid @RequestBody Creative input) {
        return ApiResult.success(service.create(user.getName(), input));
    }

    @PutMapping("/ads/{id}")
    public ApiResult<?> update(Principal user, @PathVariable long id, @Valid @RequestBody Creative input) {
        return ApiResult.success(service.update(user.getName(), id, input));
    }

    @PostMapping("/ads/{id}/submit")
    public ApiResult<?> submit(Principal user, @PathVariable long id) {
        return ApiResult.success(service.submit(user.getName(), id));
    }

    @PostMapping("/admin/ads/{id}/audit")
    public ApiResult<?> review(Principal user, @PathVariable long id, @Valid @RequestBody Review input) {
        return ApiResult.success(service.review(user.getName(), id, input));
    }

    @PutMapping("/ads/{id}/status")
    public ApiResult<?> status(Principal user, @PathVariable long id, @Valid @RequestBody Delivery input) {
        return ApiResult.success(service.delivery(user.getName(), id, input.status()));
    }

    @DeleteMapping("/ads/{id}")
    public ApiResult<?> delete(Principal user, @PathVariable long id) {
        service.delete(user.getName(), id);
        return ApiResult.success(null);
    }
}
