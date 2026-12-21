package com.newsmedia.controller;

import com.newsmedia.dao.ReaderDao;
import com.newsmedia.dao.ReaderDao.Reader;
import com.newsmedia.dto.ApiResult;
import com.newsmedia.dto.RegistrationContact;
import com.newsmedia.service.AccountContactPublisher;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.*;
import java.nio.charset.StandardCharsets;
import java.security.Principal;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.HttpSessionCsrfTokenRepository;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
@RequestMapping("/api")
public class ReaderController {
    record Credentials(@NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,24}") String username,
                       @NotBlank @Size(min = 8, max = 72) String password) {}
    record Registration(@NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,24}") String username,
                        @NotBlank @Size(min = 8, max = 72) String password,
                        @NotNull @Valid RegistrationContact contact) {}
    record Session(Reader user) {}
    record CommentInput(@NotBlank @Size(max = 300) String body) {}
    private final ReaderDao readers;
    private final AccountContactPublisher contacts;
    private final PasswordEncoder passwords;
    private final String unknownUserHash;

    public ReaderController(ReaderDao readers, PasswordEncoder passwords, AccountContactPublisher contacts) {
        this.readers = readers;
        this.passwords = passwords;
        this.contacts = contacts;
        this.unknownUserHash = passwords.encode(java.util.UUID.randomUUID().toString());
    }

    @GetMapping("/auth/session")
    public ApiResult<Session> session(Principal principal) {
        var account = principal == null ? null : readers.account(principal.getName());
        return ApiResult.success(new Session(account == null ? null : account.reader()));
    }

    @PostMapping("/auth/register")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<Session> register(@Valid @RequestBody Registration input,
                                       HttpServletRequest request, HttpServletResponse response) {
        checkLength(input.password());
        if (!readers.register(input.username(), passwords.encode(input.password()), input.contact())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, input.contact().duplicateMessage());
        }
        contacts.publishFor(input.username());
        return signIn(readers.account(input.username()).reader(), request, response);
    }

    @PostMapping("/auth/login")
    public ApiResult<Session> login(@Valid @RequestBody Credentials input,
                                    HttpServletRequest request, HttpServletResponse response) {
        checkLength(input.password());
        var account = readers.account(input.username());
        if (!passwords.matches(input.password(), account == null ? unknownUserHash : account.passwordHash()) || account == null) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "账号或密码错误");
        }
        return signIn(account.reader(), request, response);
    }

    @GetMapping("/articles/{id}/comments")
    public ApiResult<?> comments(@PathVariable long id) { return ApiResult.success(readers.comments(id)); }

    @PostMapping("/articles/{id}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    public ApiResult<?> comment(@PathVariable long id, @Valid @RequestBody CommentInput input, Principal principal) {
        var account = principal == null ? null : readers.account(principal.getName());
        if (account == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "登录后可以发表评论");
        if (!readers.addComment(id, account.reader().id(), input.body().strip())) {
            throw new ResponseStatusException(HttpStatus.NOT_FOUND, "新闻不存在");
        }
        return ApiResult.success(readers.comments(id));
    }

    private static void checkLength(String password) {
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "密码最多 72 字节");
        }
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
