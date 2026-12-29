package com.adplatform.dao;

import com.adplatform.dto.Requests.Application;
import com.adplatform.model.*;
import java.util.*;
import org.springframework.jdbc.core.DataClassRowMapper;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class MemberDao {

  private static final String MEMBER_SELECT = """
    SELECT m.*, a.role AS member_type FROM members m JOIN accounts a ON a.id=m.account_id
    """;
  private final JdbcTemplate db;

  public MemberDao(JdbcTemplate db) {
    this.db = db;
  }

  private <T> T first(List<T> rows) {
    return rows.isEmpty() ? null : rows.getFirst();
  }

  public void createMember(long id, Application a) {
    db.update(
      "INSERT INTO members(account_id,member_name,website_name,website_url) VALUES (?,?,?,?)",
      id,
      a.websiteName(),
      a.websiteName(),
      a.websiteUrl()
    );
  }

  public Member own(long id) {
    return first(
      db.query(
        MEMBER_SELECT + "WHERE m.account_id=?",
        DataClassRowMapper.newInstance(Member.class),
        id
      )
    );
  }

  public Member member(long id, boolean lock) {
    return first(
      db.query(
        MEMBER_SELECT + "WHERE m.id=?" + (lock ? " FOR UPDATE OF m" : ""),
        DataClassRowMapper.newInstance(Member.class),
        id
      )
    );
  }

  public List<Member> members(String name, String type, String state) {
    return db.query(
      MEMBER_SELECT + "WHERE m.member_name ILIKE ? AND (?='' OR a.role=?) AND (?='' OR m.review_status=?) ORDER BY m.created_at DESC LIMIT 500",
      DataClassRowMapper.newInstance(Member.class),
      "%" + name + "%",
      type,
      type,
      state,
      state
    );
  }

  public void resubmit(long id, Application a) {
    db.update(
      """
      UPDATE members SET member_name=CASE WHEN member_name=website_name THEN ? ELSE member_name END,
        website_name=?,website_url=?,review_status='PENDING',rejection_reason=NULL,reviewed_by=NULL,
        reviewed_at=NULL,updated_at=now() WHERE id=?
      """,
      a.websiteName(),
      a.websiteName(),
      a.websiteUrl(),
      id
    );
  }

  public void review(long id, long reviewer, String result, String reason) {
    db.update(
      "UPDATE members SET review_status=?,rejection_reason=?,reviewed_by=?,reviewed_at=now(),updated_at=now() WHERE id=?",
      result,
      reason,
      reviewer,
      id
    );
    db.update(
      "INSERT INTO member_reviews(member_id,reviewer_id,result,reason) VALUES (?,?,?,?)",
      id,
      reviewer,
      result,
      reason
    );
  }

  public List<Map<String, Object>> reviews(long id) {
    return db.queryForList(
      "SELECT r.*,a.username AS reviewer_name FROM member_reviews r JOIN accounts a ON a.id=r.reviewer_id WHERE member_id=? ORDER BY r.id DESC",
      id
    );
  }

  public void status(long id, String s) {
    db.update("UPDATE members SET status=?,updated_at=now() WHERE id=?", s, id);
  }
}
