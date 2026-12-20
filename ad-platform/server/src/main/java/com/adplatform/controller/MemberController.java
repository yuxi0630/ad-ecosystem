package com.adplatform.controller;

import com.adplatform.dto.Requests.*;
import com.adplatform.service.*;
import jakarta.validation.Valid;
import java.security.Principal;
import java.util.*;
import org.springframework.web.bind.annotation.*;

@RestController
public class MemberController {

  private final MemberService service;

  public MemberController(MemberService service) {
    this.service = service;
  }

  @GetMapping({"/api/member/me", "/api/members/me"})
  public Map<String, Object> own(Principal p) {
    var m = service.own(p.getName());
    return service.detail(m.id());
  }

  @PutMapping({"/api/member/me", "/api/members/me"})
  public void edit(Principal p, @Valid @RequestBody Application a) {
    service.resubmit(p.getName(), a);
  }
}
