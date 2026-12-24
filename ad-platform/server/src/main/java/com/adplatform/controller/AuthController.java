package com.adplatform.controller;

import com.adplatform.dto.Requests.*;
import com.adplatform.service.*;
import jakarta.servlet.http.*;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.Map;
import org.springframework.security.core.context.*;
import org.springframework.security.web.context.HttpSessionSecurityContextRepository;
import org.springframework.security.web.csrf.*;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/auth")
public class AuthController {

  private final AccountService service;
  private final PublisherRegistrationService publisherRegistration;
  private static final org.slf4j.Logger LOG = org.slf4j.LoggerFactory.getLogger(AuthController.class);

  public AuthController(AccountService service, PublisherRegistrationService publisherRegistration) {
    this.service = service;
    this.publisherRegistration = publisherRegistration;
  }

  @GetMapping("/csrf")
  public Map<String, String> csrf(CsrfToken token) {
    return Map.of(
      "token",
      token.getToken(),
      "headerName",
      token.getHeaderName()
    );
  }

  @PostMapping("/register")
  @ResponseStatus(org.springframework.http.HttpStatus.CREATED)
  public Map<String, String> register(@Valid @RequestBody Registration r, HttpSession session) {
    return publisherRegistration.start(r,session);
  }

  @PostMapping("/login")
  public Map<String, Object> login(
    @Valid @RequestBody Login l,
    HttpServletRequest q,
    HttpServletResponse s
  ) {
    var auth = service.authenticate(l);
    if (q.getSession(false) != null) q.changeSessionId();
    var context = SecurityContextHolder.createEmptyContext();
    context.setAuthentication(auth);
    SecurityContextHolder.setContext(context);
    new HttpSessionSecurityContextRepository().saveContext(context, q, s);
    new HttpSessionCsrfTokenRepository().saveToken(null, q, s);
    LOG.info("authentication result=success");
    return service.user(auth.getName());
  }

  @GetMapping("/me")
  public Map<String, Object> me(Principal p) {
    return service.user(p.getName());
  }

  @PutMapping("/password")
  public Map<String, String> password(
    @Valid @RequestBody Password p,
    Principal principal,
    HttpServletRequest q
  ) {
    service.password(principal.getName(), p);
    q.getSession().invalidate();
    SecurityContextHolder.clearContext();
    return Map.of("message", "密码已更新，请重新登录");
  }
}
