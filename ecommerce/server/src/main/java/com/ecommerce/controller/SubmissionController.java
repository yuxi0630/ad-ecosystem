package com.ecommerce.controller;

import com.ecommerce.dto.ApiResult;
import com.ecommerce.dto.ShopRequests.AdInput;
import com.ecommerce.service.SubmissionService;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/submissions")
public class SubmissionController {
    private final SubmissionService service;
    public SubmissionController(SubmissionService service) { this.service = service; }

    @GetMapping
    public ApiResult<?> list(Principal user) { return ApiResult.success(service.list(user.getName())); }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<?> submit(Principal user, @Valid @RequestBody AdInput input) {
        return ApiResult.success(service.submit(user.getName(), input));
    }

    @PostMapping("/{id}/withdraw")
    public ApiResult<?> withdraw(Principal user, @PathVariable UUID id) {
        return ApiResult.success(service.withdraw(user.getName(), id));
    }

}

