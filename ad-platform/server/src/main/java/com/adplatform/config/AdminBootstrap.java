package com.adplatform.config;

import com.adplatform.dao.AccountDao;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

@Component
public class AdminBootstrap implements CommandLineRunner {

  private final AccountDao dao;
  private final PasswordEncoder encoder;
  private final String username, password;

  public AdminBootstrap(
    AccountDao dao,
    PasswordEncoder encoder,
    @Value("${app.admin-username}") String username,
    @Value("${app.admin-password}") String password
  ) {
    this.dao = dao;
    this.encoder = encoder;
    this.username = username;
    this.password = password;
  }

  public void run(String... args) {
    if (username.isBlank() && password.isBlank()) return;
    if (
      !username.matches("[A-Za-z0-9_]{3,64}") ||
      password.length() < 6 ||
      password.getBytes(java.nio.charset.StandardCharsets.UTF_8).length > 72
    ) throw new IllegalStateException("管理员初始化配置不合法");
    var existing = dao.account(username);
    if (existing == null) dao.createAccount(
      username,
      encoder.encode(password),
      "ADMIN"
    );
    else if (!"ADMIN".equals(existing.role())) throw new IllegalStateException(
      "初始化管理员用户名已被占用"
    );
  }
}
