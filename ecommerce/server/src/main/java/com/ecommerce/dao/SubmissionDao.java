package com.ecommerce.dao;

import java.math.BigDecimal;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class SubmissionDao {
    public record Submission(UUID id, long merchantId, long productId, String title, BigDecimal totalBudget,
                             Long platformAdId, String auditStatus, String reason) {}

    private final JdbcTemplate db;
    public SubmissionDao(JdbcTemplate db) { this.db = db; }

    public Submission find(UUID id, long merchant) {
        return db.query("SELECT * FROM ad_submissions WHERE id=? AND merchant_id=?",
            (rs, row) -> rowMapper(rs), id, merchant).stream().findFirst().orElse(null);
    }

    public List<Submission> list(long merchant) {
        return db.query("SELECT * FROM ad_submissions WHERE merchant_id=? AND audit_status NOT IN ('WITHDRAWN', 'DELETED') ORDER BY created_at DESC",
                        (rs, row) -> rowMapper(rs), merchant);
    }

    public Submission record(UUID id, long merchant, long product, String title, BigDecimal budget, long adId,
                             String state, String reason) {
        db.update("""
            INSERT INTO ad_submissions(id,merchant_id,product_id,title,total_budget,platform_ad_id,audit_status,reason)
            VALUES (?,?,?,?,?,?,?,?) ON CONFLICT(id) DO NOTHING
            """, id, merchant, product, title, budget, adId, state, reason);
        return find(id, merchant);
    }

    public void refresh(Submission submission, String state, String reason) {
        db.update("UPDATE ad_submissions SET audit_status=?,reason=? WHERE id=? AND merchant_id=? AND audit_status=?",
                  state, reason, submission.id(), submission.merchantId(), submission.auditStatus());
    }

    private static Submission rowMapper(java.sql.ResultSet rs) throws java.sql.SQLException {
        return new Submission(rs.getObject("id", UUID.class), rs.getLong("merchant_id"), rs.getLong("product_id"),
            rs.getString("title"), rs.getBigDecimal("total_budget"), rs.getObject("platform_ad_id", Long.class),
            rs.getString("audit_status"), rs.getString("reason"));
    }
}

