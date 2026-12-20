package com.adplatform.service;

import static com.adplatform.service.BusinessRules.require;

import com.adplatform.dao.*;
import com.adplatform.dto.Requests.*;
import com.adplatform.dto.Responses;
import com.adplatform.model.Account;
import java.util.*;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.*;
import org.springframework.security.core.Authentication;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class AccountService {

  private final AccountDao accounts;
  private final PasswordEncoder encoder;

  private final MemberDao members;
  private final AuthenticationManager manager;

  public AccountService(
    AccountDao accounts,
    MemberDao members,
    PasswordEncoder encoder,
    AuthenticationManager manager
  ) {
    this.accounts = accounts;
    this.members = members;
    this.encoder = encoder;
    this.manager = manager;
  }

  private Account requireAccount(String name) {
    var account = accounts.account(name);
    if (account == null) throw new ResponseStatusException(
      HttpStatus.UNAUTHORIZED,
      "会话已失效"
    );
    return account;
  }

  public Map<String, Object> user(String name) {
    return Responses.account(requireAccount(name));
  }

  public long id(String name) {
    return requireAccount(name).id();
  }

  public void password(String name, Password p) {
    var a = requireAccount(name);
    require(
      encoder.matches(p.currentPassword(), a.passwordHash()),
      "当前密码错误"
    );
    require(
      p
        .newPassword()
        .getBytes(java.nio.charset.StandardCharsets.UTF_8)
        .length <= 72,
      "密码最多72字节"
    );
    accounts.password(a.id(), encoder.encode(p.newPassword()));
  }

  @Transactional
  public void register(Registration r) {
    require(
      r.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length <=
        72,
      "密码最多72字节"
    );
    long id = accounts.createAccount(
      r.username(),
      encoder.encode(r.password()),
      r.role()
    );
    members.createMember(id, r.role(), r.application());
  }

  public Authentication authenticate(Login login) {
    if (login.password().getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72) {
      throw new BadCredentialsException("Invalid credentials");
    }
    return manager.authenticate(
      UsernamePasswordAuthenticationToken.unauthenticated(
        login.username(),
        login.password()
      )
    );
  }
}
