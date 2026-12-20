package com.socialmedia.controller;

import com.socialmedia.dto.ApiResult;
import java.util.Map;
import org.springframework.security.web.csrf.CsrfToken;
import org.springframework.web.bind.annotation.*;

@RestController
public class CsrfController {
    @GetMapping("/api/auth/csrf")
    public ApiResult<?> csrf(CsrfToken token) {
        return ApiResult.success(Map.of("token", token.getToken(), "headerName", token.getHeaderName()));
    }
}

