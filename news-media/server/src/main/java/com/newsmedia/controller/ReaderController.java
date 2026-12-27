package com.newsmedia.controller;

import com.newsmedia.dto.ApiResult;
import com.newsmedia.dto.RegistrationContact;
import com.newsmedia.model.Reader;
import com.newsmedia.service.ReaderService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api")
public class ReaderController {
    record Credentials(@NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,24}") String username,
                       @NotBlank @Size(max = 72) String password) {}
    record Registration(@NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,24}") String username,
                        @NotBlank @Size(min = 6, max = 72) String password,
                        @NotNull @Valid RegistrationContact contact,
                               @AssertTrue(message="请勾选个性化广告授权后注册") boolean advertisingAuthorized) {}
    record Session(Reader user) {}
    record ProfileInput(@NotBlank @Size(max = 40) String nickname) {}
    private final ReaderService readers;

    public ReaderController(ReaderService readers) {
        this.readers = readers;
    }

    private String currentUser(Principal principal) {
        if (principal == null) throw new org.springframework.web.server.ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        return principal.getName();
    }

    @GetMapping("/reader/profile")
    public ApiResult<?> profile(Principal principal) { return ApiResult.success(readers.profile(currentUser(principal))); }

    @PutMapping("/reader/profile")
    public ApiResult<?> profile(Principal principal, @Valid @RequestBody ProfileInput input) {
        return ApiResult.success(readers.updateProfile(currentUser(principal), input.nickname()));
    }

    @GetMapping("/reader/comments")
    public ApiResult<?> comments(Principal principal) { return ApiResult.success(readers.ownComments(currentUser(principal))); }

    @GetMapping("/auth/session")
    public ApiResult<Session> session(Principal principal) {
        var reader = principal == null ? null : readers.find(principal.getName());
        return ApiResult.success(new Session(reader));
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<Session> register(@Valid @RequestBody Registration input,
                                       HttpServletRequest request, HttpServletResponse response) {
        return signIn(readers.register(input.username(), input.password(), input.contact()), request, response);
    }

    @PostMapping("/auth/login")
    public ApiResult<Session> login(@Valid @RequestBody Credentials input,
                                    HttpServletRequest request, HttpServletResponse response) {
        return signIn(readers.authenticate(input.username(), input.password()), request, response);
    }

    private static ApiResult<Session> signIn(Reader reader, HttpServletRequest request, HttpServletResponse response) {
        if (request.getSession(false) != null) request.changeSessionId();
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(UsernamePasswordAuthenticationToken.authenticated(reader.username(), null, List.of()));
        SecurityContextHolder.setContext(context);
        new HttpSessionSecurityContextRepository().saveContext(context, request, response);
        new HttpSessionCsrfTokenRepository().saveToken(null, request, response);
        return ApiResult.success(new Session(reader));
    }
}
