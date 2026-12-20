package com.adplatform.controller;

import com.adplatform.dto.Requests.*;
import com.adplatform.service.*;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class AdminMemberController {

  private final MemberService service;
  private final CredentialService credentials;

  public AdminMemberController(
    MemberService service,
    CredentialService credentials
  ) {
    this.service = service;
    this.credentials = credentials;
  }

  @GetMapping("/api/admin/members")
  public List<Map<String, Object>> list(
    @RequestParam(defaultValue = "") String name,
    @RequestParam(defaultValue = "") String type,
    @RequestParam(defaultValue = "") String state
  ) {
    return service.list(name, type, state);
  }

  @GetMapping("/api/admin/members/{id}")
  public Map<String, Object> detail(@PathVariable long id) {
    return service.detail(id);
  }

  @PostMapping({"/api/admin/members/{id}/reviews", "/api/admin/members/{id}/audit"})
  public void review(
    @PathVariable long id,
    Principal p,
    @Valid @RequestBody Review r
  ) {
    service.review(id, p.getName(), r);
  }

  @PutMapping("/api/admin/members/{id}/status")
  public void status(@PathVariable long id, @Valid @RequestBody Status s) {
    service.status(id, s.status());
  }

  @PutMapping("/api/admin/members/{id}/account-status")
  public void accountStatus(
    @PathVariable long id,
    @Valid @RequestBody Status s
  ) {
    service.accountStatus(id, s.status());
  }

  @PostMapping("/api/admin/members/{id}/credentials")
  public Map<String, Object> generate(@PathVariable long id) {
    return credentials.generate(id);
  }

  @DeleteMapping("/api/admin/members/{id}/credentials")
  public void revoke(@PathVariable long id) {
    credentials.revoke(id);
  }
}
