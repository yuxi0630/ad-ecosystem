package com.ecommerce.controller;

import com.ecommerce.dto.ApiResult;
import com.ecommerce.dto.ShopRequests.*;
import com.ecommerce.model.ShopUser;
import com.ecommerce.service.AccountContactPublisher;
import com.ecommerce.service.UserService;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.Map;
import org.slf4j.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ShopAccountController {
    private static final Logger LOG = LoggerFactory.getLogger(ShopAccountController.class);
    private final UserService service;
    private final AccountContactPublisher contacts;

    public ShopAccountController(UserService service, AccountContactPublisher contacts) {
        this.service = service;
        this.contacts = contacts;
    }

    @GetMapping("/auth/csrf")
    public ApiResult<?> csrf(CsrfToken token) {
        return ApiResult.success(Map.of("token", token.getToken(), "headerName", token.getHeaderName()));
    }

    @GetMapping("/session")
    public ApiResult<ShopUser> session(Principal principal) {
        return ApiResult.success(principal == null ? null : service.require(principal.getName()));
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<Void> register(@Valid @RequestBody Registration input) {
        service.register(input);
        contacts.publishFor(input.username());
        return ApiResult.success(null);
    }

    @PostMapping("/login")
    public ApiResult<ShopUser> login(@Valid @RequestBody Login input, HttpServletRequest request,
                                    HttpServletResponse response) {
        var authentication = service.login(input);
        if (request.getSession(false) != null) request.changeSessionId();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context, request, response);
        new HttpSessionCsrfTokenRepository().saveToken(null, request, response);
        LOG.info("authentication result=success");
        return ApiResult.success(service.require(authentication.getName()));
    }

    @PostMapping("/profile")
    public ApiResult<ShopUser> profile(@Valid @RequestBody Profile input, Principal principal) {
        return ApiResult.success(service.profile(principal.getName(), input));
    }
}

