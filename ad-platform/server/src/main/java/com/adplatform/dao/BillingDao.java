package com.adplatform.dao;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class BillingDao {
    public record Delivery(UUID id, long adId, UUID mediaSite, OffsetDateTime deliveredAt,
                           String billingType, BigDecimal unitPrice, BigDecimal mediaShare) {}
    private final JdbcTemplate db;
    public BillingDao(JdbcTemplate db) { this.db = db; }

    public Delivery lock(UUID id, UUID site) {
        return db.query("""
            SELECT * FROM ad_delivery_records WHERE id=? AND media_site_id=? FOR UPDATE
            """, (rs,row) -> new Delivery(id,rs.getLong("ad_id"),site,rs.getObject("delivered_at",OffsetDateTime.class),
                rs.getString("billing_type"),rs.getBigDecimal("unit_price"),rs.getBigDecimal("media_share")), id,site)
            .stream().findFirst().orElse(null);
    }

    public boolean record(boolean impression, UUID delivery, UUID event, OffsetDateTime time) {
        String sql = impression
            ? "INSERT INTO impression_records(delivery_id,event_id,occurred_at) VALUES (?,?,?) ON CONFLICT DO NOTHING"
            : "INSERT INTO click_records(delivery_id,event_id,occurred_at) VALUES (?,?,?) ON CONFLICT DO NOTHING";
        return db.update(sql,delivery,event,time) == 1;
    }

    public boolean debit(long ad, BigDecimal amount) {
        return db.update("""
            UPDATE ads SET spent_amount=spent_amount+?,
              delivery_status=CASE
                WHEN delivery_status='ACTIVE' AND total_budget-spent_amount-? <
                  CASE WHEN billing_type='CPM' THEN unit_price/1000 ELSE unit_price END THEN 'BUDGET_EXHAUSTED'
                ELSE delivery_status END
            WHERE id=? AND total_budget-spent_amount>=?
            """,amount,amount,ad,amount) == 1;
    }

    public long ledger(Delivery delivery, UUID event, BigDecimal attempted, BigDecimal amount,
                       BigDecimal media, String result) {
        return db.queryForObject("""
            INSERT INTO billing_records(delivery_id,event_id,billing_type,unit_price,media_share,
                attempted_amount,amount,media_amount,platform_amount,result)
            VALUES (?,?,?,?,?,?,?,?,?,?) RETURNING id
            """, Long.class, delivery.id(),event,delivery.billingType(),delivery.unitPrice(),delivery.mediaShare(),
            attempted,amount,media,amount.subtract(media),result);
    }
}

