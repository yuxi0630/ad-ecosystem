package com.adplatform.dao;

import java.time.LocalDate;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class ReportingDao {
    public record Scope(Long advertiser, UUID media, boolean publisher, boolean administrator) {}
    public record Filter(LocalDate from, LocalDate to, Long ad, UUID media, Long slot) {}
    private final NamedParameterJdbcTemplate db;
    public ReportingDao(NamedParameterJdbcTemplate db) { this.db = db; }

    public List<Map<String,Object>> statistics(Scope scope, Filter filter, boolean daily) {
        String groupBy = daily ? "f.date" : "f.date,f.ad_id,f.media_site_id,f.slot_id";
        String select = daily ? "f.date" : """
            f.date,f.ad_id AS "adId", f.media_site_id AS "mediaSiteId",f.slot_id AS "slotId",
            max(a.title) AS title,max(a.total_budget-a.spent_amount) AS "remainingBudget"
            """;
        String money = scope.publisher() ? "0 AS spend,sum(f.media) AS revenue,0 AS \"platformRevenue\""
                : scope.administrator() ? "sum(f.amount) AS spend,sum(f.media) AS revenue,sum(f.platform) AS \"platformRevenue\""
                : "sum(f.amount) AS spend,0 AS revenue,0 AS \"platformRevenue\"";
        if (scope.publisher() && !daily) {
            select = "f.date,f.ad_id AS \"adId\",f.media_site_id AS \"mediaSiteId\",f.slot_id AS \"slotId\",max(a.title) AS title";
        }
        var args = new HashMap<String,Object>();
        var conditions = new StringBuilder(" WHERE TRUE");
        condition(conditions,args,"f.date >= :from","from",filter.from());
        condition(conditions,args,"f.date <= :to","to",filter.to());
        condition(conditions,args,"f.ad_id = :ad","ad",filter.ad());
        condition(conditions,args,"f.media_site_id = :media","media",filter.media());
        condition(conditions,args,"f.slot_id = :slot","slot",filter.slot());
        condition(conditions,args,"a.advertiser_id = :owner","owner",scope.advertiser());
        condition(conditions,args,"f.media_site_id = :publisher","publisher",scope.media());
        return db.queryForList("""
            WITH facts AS (
              SELECT (i.received_at AT TIME ZONE 'Asia/Shanghai')::date AS date,d.ad_id,d.media_site_id,d.slot_id,
                  1 AS impressions,0 AS clicks,0::numeric AS amount,0::numeric AS media,0::numeric AS platform
              FROM impression_records i JOIN ad_delivery_records d ON d.id=i.delivery_id
              UNION ALL
              SELECT (c.received_at AT TIME ZONE 'Asia/Shanghai')::date,d.ad_id,d.media_site_id,d.slot_id,0,1,0,0,0
              FROM click_records c JOIN ad_delivery_records d ON d.id=c.delivery_id
              UNION ALL
              SELECT (b.charged_at AT TIME ZONE 'Asia/Shanghai')::date,d.ad_id,d.media_site_id,d.slot_id,0,0,b.amount,
                  b.media_amount,b.platform_amount FROM billing_records b JOIN ad_delivery_records d ON d.id=b.delivery_id
              WHERE b.result='CHARGED'
            )
            SELECT %s,sum(f.impressions) AS impressions,sum(f.clicks) AS clicks,%s,
              CASE WHEN sum(f.impressions)=0 THEN 0
                ELSE round(100.0*sum(f.clicks)/sum(f.impressions),2) END AS ctr
            FROM facts f JOIN ads a ON a.id=f.ad_id
            """.formatted(select,money) + conditions + " GROUP BY " + groupBy + " ORDER BY " + groupBy + " DESC",args);
    }

    public List<Map<String,Object>> charges(Scope scope, Filter filter) {
        var conditions = new StringBuilder(" WHERE TRUE");
        var args = new HashMap<String,Object>();
        condition(conditions,args,"(b.charged_at AT TIME ZONE 'Asia/Shanghai')::date >= :from","from",filter.from());
        condition(conditions,args,"(b.charged_at AT TIME ZONE 'Asia/Shanghai')::date <= :to","to",filter.to());
        condition(conditions,args,"d.ad_id=:ad","ad",filter.ad());
        condition(conditions,args,"d.media_site_id=:media","media",filter.media());
        condition(conditions,args,"d.slot_id=:slot","slot",filter.slot());
        condition(conditions,args,"a.advertiser_id=:owner","owner",scope.advertiser());
        condition(conditions,args,"d.media_site_id=:publisher","publisher",scope.media());
        String money = scope.publisher() ? "b.media_amount AS amount"
            : scope.administrator() ? "b.amount, b.media_amount AS \"mediaAmount\", b.platform_amount AS \"platformAmount\""
            : "b.amount";
        return db.queryForList("""
            SELECT b.id,d.ad_id AS "adId",d.media_site_id AS "mediaSiteId",d.slot_id AS "slotId",
                b.delivery_id AS "deliveryId",b.event_id AS "eventId",b.billing_type AS "billingType",
                b.result,b.charged_at AS time,%s FROM billing_records b
            JOIN ad_delivery_records d ON d.id=b.delivery_id JOIN ads a ON a.id=d.ad_id
            """.formatted(money) + conditions + " ORDER BY b.charged_at DESC,b.id DESC LIMIT 100",args);
    }

    public List<Map<String,Object>> settlements(Scope scope) {
        var args = new HashMap<String,Object>();
        var conditions = new StringBuilder(" WHERE TRUE");
        if (scope.publisher()) {
            condition(conditions,args,"s.kind='PUBLISHER' AND m.site_id=:publisher","publisher",scope.media());
        } else {
            condition(conditions,args,"s.kind='ADVERTISER' AND s.member_id=:advertiser","advertiser",scope.advertiser());
        }
        return db.queryForList("""
            SELECT s.id,s.statement_date AS period,s.kind,s.member_id AS "memberId",s.amount,'SETTLED' AS status
            FROM settlements s JOIN site_credentials m ON m.member_id=s.member_id
            """ + conditions + " ORDER BY s.statement_date DESC,s.id DESC",args);
    }

    public int settle(LocalDate before) {
        return db.update("""
            WITH charges AS (
                SELECT (b.charged_at AT TIME ZONE 'Asia/Shanghai')::date AS day,a.advertiser_id AS advertiser,
                    c.member_id AS publisher,b.amount,b.media_amount
                FROM billing_records b JOIN ad_delivery_records d ON d.id=b.delivery_id
                JOIN ads a ON a.id=d.ad_id JOIN site_credentials c ON c.site_id=d.media_site_id
                WHERE b.result='CHARGED' AND (b.charged_at AT TIME ZONE 'Asia/Shanghai')::date < :before
            ), statements AS (
                SELECT day,'ADVERTISER' AS kind,advertiser AS member_id,round(sum(amount),2) AS amount
                    FROM charges GROUP BY day,advertiser
                UNION ALL
                SELECT day,'PUBLISHER',publisher,round(sum(media_amount),2) FROM charges GROUP BY day,publisher
            )
            INSERT INTO settlements(statement_date,kind,member_id,amount)
              SELECT day,kind,member_id,amount FROM statements
            ON CONFLICT(statement_date,kind,member_id) DO UPDATE SET amount=excluded.amount
              WHERE settlements.amount<>excluded.amount
            """,Map.of("before",before));
    }

    private static void condition(StringBuilder where, Map<String,Object> args, String expression, String name, Object value) {
        if (value != null) {
            where.append(" AND ").append(expression);
            args.put(name,value);
        }
    }
}

