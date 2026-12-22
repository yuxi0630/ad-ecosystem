package com.adplatform.dao;

import com.adplatform.model.*;
import java.util.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class CredentialDao {

  private final JdbcTemplate db;

  public CredentialDao(JdbcTemplate db) {
    this.db = db;
  }

  private <T> T first(List<T> rows) {
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public SiteCredential credential(long id) {
    return first(
      db.query(
        "SELECT site_id,left(api_key,6) || '…' AS api_key,status,created_at,updated_at FROM site_credentials WHERE member_id=?",
        DataClassRowMapper.newInstance(SiteCredential.class),
        id
      )
    );
  }

  public boolean hasIssuedCredentials() {
    return Boolean.TRUE.equals(db.queryForObject(
      "SELECT EXISTS (SELECT 1 FROM site_credentials)", Boolean.class
    ));
  }

  public void revoke(long id) {
    db.update(
      "UPDATE site_credentials SET status='DISABLED',updated_at=now() WHERE member_id=?",
      id
    );
  }

  public void credential(long id, UUID site, String key, String encrypted) {
    db.update(
      "INSERT INTO site_credentials(member_id,site_id,api_key,secret_ciphertext,status) VALUES (?,?,?,?,'ACTIVE') ON CONFLICT(member_id) DO UPDATE SET api_key=excluded.api_key,secret_ciphertext=excluded.secret_ciphertext,status='ACTIVE',updated_at=now()",
      id,
      site,
      key,
      encrypted
    );
  }
}
