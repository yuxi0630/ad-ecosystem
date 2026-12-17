package com.adplatform.dao;

import com.adplatform.model.*;
import java.util.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class AccountDao {

  private final JdbcTemplate db;

  public AccountDao(JdbcTemplate db) {
    this.db = db;
  }

  private <T> T first(List<T> rows) {
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public Account account(String name) {
    return first(
      db.query(
        "SELECT * FROM accounts WHERE username=?",
        DataClassRowMapper.newInstance(Account.class),
        name
      )
    );
  }

  public Account account(long id) {
    return first(
      db.query(
        "SELECT * FROM accounts WHERE id=?",
        DataClassRowMapper.newInstance(Account.class),
        id
      )
    );
  }

  public long createAccount(String name, String hash, String role) {
    return db.queryForObject(
      "INSERT INTO accounts(username,password_hash,role) VALUES (?,?,?) RETURNING id",
      Long.class,
      name,
      hash,
      role
    );
  }

  public void password(long id, String hash) {
    db.update("UPDATE accounts SET password_hash=? WHERE id=?", hash, id);
  }

  public void accountStatus(long id, String status) {
    db.update("UPDATE accounts SET status=? WHERE id=?", status, id);
  }
}
