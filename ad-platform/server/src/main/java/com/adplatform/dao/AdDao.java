package com.adplatform.dao;

import com.adplatform.dto.AdRequests.*;
import com.adplatform.dto.AdminAd;
import com.adplatform.model.Ad;
import java.sql.Array;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class AdDao {
    private static final RowMapper<Ad> ROW = (rs, row) -> {
        Array tags = rs.getArray("tags");
        try {
            return new Ad(rs.getLong("id"), rs.getLong("advertiser_id"), rs.getObject("site_id", UUID.class),
                rs.getLong("product_id"), rs.getString("title"), rs.getString("description"), rs.getString("image_url"),
                rs.getString("target_url"), rs.getString("category"), List.of((String[]) tags.getArray()),
                rs.getString("billing_type"), rs.getBigDecimal("unit_price"), rs.getBigDecimal("total_budget"),
                rs.getBigDecimal("spent_amount"), rs.getObject("start_time", OffsetDateTime.class),
                rs.getObject("end_time", OffsetDateTime.class), rs.getString("audit_status"),
                rs.getString("delivery_status"), rs.getString("reason"), rs.getString("slot_format"), rs.getString("creative_size"));
        } finally { tags.free(); }
    };

    private final JdbcTemplate db;

    public AdDao(JdbcTemplate db) { this.db = db; }

    public List<AdminAd> adminList() {
        return db.query("""
            SELECT a.*, m.website_name AS applicant_website, account.username AS advertiser_username
            FROM ads a
            JOIN members m ON m.id = a.advertiser_id
            JOIN accounts account ON account.id = m.account_id
            WHERE a.audit_status NOT IN ('WITHDRAWN', 'DELETED')
            ORDER BY a.id DESC
            """, (rs, row) -> new AdminAd(ROW.mapRow(rs, row), rs.getString("applicant_website"),
                rs.getString("advertiser_username"), rs.getObject("submission_id") != null));
    }

    public List<Ad> list(long member) {
        return db.query("SELECT * FROM ads WHERE advertiser_id=? AND audit_status NOT IN ('WITHDRAWN', 'DELETED') ORDER BY id DESC", ROW, member);
    }

    public boolean hasCurrentAd(UUID site, long product, long exceptId) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS (SELECT 1 FROM ads WHERE site_id=? AND product_id=? AND id<>?
                AND audit_status IN ('DRAFT','PENDING','APPROVED'))
            """, Boolean.class, site, product, exceptId));
    }

    public Ad get(long id, boolean lock) {
        return db.query("SELECT * FROM ads WHERE id=?" + (lock ? " FOR UPDATE" : ""), ROW, id)
            .stream().findFirst().orElse(null);
    }

    public Ad submitted(UUID site, UUID request) {
        return db.query("SELECT * FROM ads WHERE site_id=? AND submission_id=?", ROW, site, request)
            .stream().findFirst().orElse(null);
    }

    public CatalogProduct product(UUID site, long product) {
        return db.query("SELECT * FROM site_products WHERE site_id=? AND product_id=?", (rs, row) -> {
            var tags = rs.getArray("tags");
            try {
                return new CatalogProduct(rs.getLong("product_id"), rs.getString("category"),
                    List.of((String[]) tags.getArray()), rs.getString("target_url"), rs.getBoolean("promotable"),
                    rs.getObject("version", OffsetDateTime.class));
            } finally { tags.free(); }
        }, site, product).stream().findFirst().orElse(null);
    }

    public void catalog(UUID site, CatalogProduct product) {
        db.update("""
            INSERT INTO site_products(site_id,product_id,category,tags,target_url,promotable,version)
            VALUES (?,?,?,?,?,?,?) ON CONFLICT(site_id,product_id) DO UPDATE
            SET category=excluded.category,tags=excluded.tags,target_url=excluded.target_url,
                promotable=excluded.promotable,version=excluded.version
            WHERE site_products.version < excluded.version
            """, site, product.productId(), product.category(), product.tags().toArray(String[]::new),
                 product.targetUrl(), product.promotable(), product.version());
        db.update("""
            UPDATE ads SET delivery_status='PAUSED'
            WHERE site_id=? AND product_id=? AND delivery_status='ACTIVE' AND EXISTS (
                SELECT 1 FROM site_products p WHERE p.site_id=ads.site_id AND p.product_id=ads.product_id
                AND NOT p.promotable
            )
            """, site, product.productId());
    }

    public long insert(long member, UUID site, UUID submission, Creative creative, CatalogProduct product, String state) {
        return db.queryForObject("""
            INSERT INTO ads(advertiser_id,site_id,submission_id,product_id,title,description,image_url,target_url,
                category,tags,billing_type,unit_price,total_budget,start_time,end_time,audit_status,slot_format,creative_size)
            VALUES (?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?) RETURNING id
            """, Long.class, member, site, submission, product.productId(), creative.title(), creative.description(),
            creative.imageUrl(), product.targetUrl(), product.category(), product.tags().toArray(String[]::new),
            creative.billingType(), creative.unitPrice(), creative.totalBudget(), creative.startTime(), creative.endTime(), state,creative.slotFormat(),creative.creativeSize());
    }

    public void edit(long id, Creative creative, CatalogProduct product) {
        db.update("""
            UPDATE ads SET title=?,description=?,image_url=?,target_url=?,category=?,tags=?,
                billing_type=?,unit_price=?,total_budget=?,start_time=?,end_time=?,audit_status='DRAFT',
                delivery_status='INACTIVE',reason=NULL,slot_format=?,creative_size=? WHERE id=?
            """, creative.title(), creative.description(), creative.imageUrl(), product.targetUrl(),
            product.category(), product.tags().toArray(String[]::new), creative.billingType(), creative.unitPrice(),
            creative.totalBudget(), creative.startTime(), creative.endTime(),creative.slotFormat(),creative.creativeSize(),id);
    }

    public void auditStatus(long id, String state, String reason) {
        db.update("UPDATE ads SET audit_status=?,reason=?,delivery_status='INACTIVE' WHERE id=?", state, reason, id);
    }

    public void review(long id, long reviewer, String state, String reason) {
        auditStatus(id, state, reason);
        db.update("INSERT INTO ad_audit_records(ad_id,reviewer_id,result,reason) VALUES (?,?,?,?)",
                  id, reviewer, state, reason);
    }

    public List<Long> finishExpired() {
        return db.queryForList("""
            UPDATE ads SET delivery_status='FINISHED'
            WHERE end_time<=now() AND delivery_status IN ('ACTIVE','PAUSED','BUDGET_EXHAUSTED')
            RETURNING id
            """,Long.class);
    }

    public void delivery(long id, String status) {
        db.update("UPDATE ads SET delivery_status=? WHERE id=?", status, id);
    }
}

