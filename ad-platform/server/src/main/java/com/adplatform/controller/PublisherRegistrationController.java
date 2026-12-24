package com.adplatform.controller;

import com.adplatform.service.PublisherRegistrationService;
import jakarta.servlet.http.HttpSession;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class PublisherRegistrationController {
    private final PublisherRegistrationService service;
    public PublisherRegistrationController(PublisherRegistrationService service) {this.service=service;}
    public record Completion(@NotNull UUID request,@NotNull UUID code) {}

    @GetMapping("/api/site/registration-authorizations/{id}")
    public com.adplatform.dto.ApiResult<Map<String,Object>> preview(@PathVariable UUID id) {
        return new com.adplatform.dto.ApiResult<>("SUCCESS","操作成功",service.preview(id));
    }

    @PostMapping("/api/auth/register/complete")
    public Map<String,Boolean> complete(@Valid @RequestBody Completion input,HttpSession session) {
        return service.complete(input.request(),input.code(),session);
    }
}
