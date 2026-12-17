package com.adplatform.service;

import static com.adplatform.exception.BusinessRules.require;

import com.adplatform.dao.*;
import java.security.SecureRandom;
import java.util.*;
import javax.crypto.Cipher;
import javax.crypto.spec.*;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CredentialService {

  private final CredentialDao credentials;
  private final AccountDao accounts;
  private final MemberService members;
  private final String encryptionKey;

  public CredentialService(
    CredentialDao credentials,
    AccountDao accounts,
    MemberService members,
    @Value("${app.credential-key}") String key
  ) {
    this.credentials = credentials;
    this.accounts = accounts;
    this.members = members;
    this.encryptionKey = key;
  }

  @Transactional
  public Map<String, Object> generate(long id) {
    var m = members.member(id, true);
    require(
      "APPROVED".equals(m.reviewStatus()) && "ACTIVE".equals(m.status()),
      "会员必须审核通过且正常启用"
    );
    require(
      "ACTIVE".equals(accounts.account(m.accountId()).status()),
      "账号已停用"
    );
    String secret = random(),
      key = random();
    String encrypted = encrypt(secret);
    var old = credentials.credential(id);
    UUID site =
      old == null
        ? UUID.randomUUID()
        : UUID.fromString(old.siteId().toString());
    credentials.credential(id, site, key, encrypted);
    return Map.of("siteId", site, "apiKey", key, "apiSecret", secret);
  }

  @Transactional
  public void revoke(long id) {
    members.member(id, true);
    credentials.revoke(id);
  }

  private String random() {
    byte[] bytes = new byte[32];
    new SecureRandom().nextBytes(bytes);
    return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
  }

  private String encrypt(String value) {
    try {
      byte[] key = Base64.getDecoder().decode(encryptionKey);
      if (key.length != 32) throw new IllegalArgumentException();
      byte[] iv = new byte[12];
      new SecureRandom().nextBytes(iv);
      Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
      c.init(
        Cipher.ENCRYPT_MODE,
        new SecretKeySpec(key, "AES"),
        new GCMParameterSpec(128, iv)
      );
      return (
        Base64.getEncoder().encodeToString(iv) +
        ":" +
        Base64.getEncoder().encodeToString(
          c.doFinal(value.getBytes(java.nio.charset.StandardCharsets.UTF_8))
        )
      );
    } catch (Exception e) {
      throw new ResponseStatusException(
        HttpStatus.SERVICE_UNAVAILABLE,
        "请配置32字节 Base64 凭证加密密钥"
      );
    }
  }
}
