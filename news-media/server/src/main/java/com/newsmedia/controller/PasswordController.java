package com.newsmedia.controller;

import com.newsmedia.service.ReaderService;
import com.adecosystem.account.PasswordChange;
import jakarta.validation.Valid;
import java.security.Principal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.server.ResponseStatusException;

@RestController
public class PasswordController {
    private final ReaderService service;
    public PasswordController(ReaderService service) { this.service = service; }
    @PutMapping("/api/account/password")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void change(Principal principal, @Valid @RequestBody PasswordChange.Input input) {
        if (principal == null) throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "请先登录");
        service.changePassword(principal.getName(), input);
    }
}
