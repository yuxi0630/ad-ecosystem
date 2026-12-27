package com.adplatform.dao;

import com.adplatform.dao.ReportingDao.Scope;
import com.adplatform.model.ReportingFilter;
import java.util.*;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;

@Repository
public class FinanceDao {
    private final NamedParameterJdbcTemplate db;
    public FinanceDao(NamedParameterJdbcTemplate db) { this.db = db; }
    private static final String RECORDS = """
        FROM billing_records b JOIN ad_delivery_records d ON d.id=b.delivery_id JOIN ads a ON a.id=d.ad_id
        JOIN members merchant ON merchant.id=a.advertiser_id
        JOIN ad_slots slot ON slot.id=d.slot_id
        JOIN site_credentials credential ON credential.site_id=d.media_site_id
        JOIN members media ON media.id=credential.member_id
        """;
    private static final String STATEMENTS = """
        FROM settlements s JOIN members m ON m.id=s.member_id JOIN accounts account ON account.id=m.account_id
        LEFT JOIN site_credentials credential ON credential.member_id=m.id
        """;

    public Map<String,Object> records(Scope scope, ReportingFilter filter, String result, int page, int size) {
        var args = new HashMap<String,Object>();
        var where = new StringBuilder(" WHERE TRUE");
        condition(where,args,"(b.charged_at AT TIME ZONE 'Asia/Shanghai')::date>=:from","from",filter.from());
        condition(where,args,"(b.charged_at AT TIME ZONE 'Asia/Shanghai')::date<=:to","to",filter.to());
        condition(where,args,"d.ad_id=:ad","ad",filter.ad());
        condition(where,args,"d.media_site_id=:media","media",filter.media());
        condition(where,args,"d.slot_id=:slot","slot",filter.slot());
        condition(where,args,"a.advertiser_id=:advertiser","advertiser",filter.advertiser());
        condition(where,args,"a.advertiser_id=:owner","owner",scope.advertiser());
        condition(where,args,"d.media_site_id=:publisher","publisher",scope.media());
        condition(where,args,"b.result=:result","result",result);
        String amount = scope.publisher() ? "b.media_amount" : "b.amount";
        var summary = new LinkedHashMap<>(db.queryForMap("SELECT count(*) AS total,coalesce(sum(" + amount + "),0) AS amount,"
            + "count(*) FILTER(WHERE b.result='CHARGED') AS \"chargedCount\",count(*) FILTER(WHERE b.result='SKIPPED_BUDGET') AS \"skippedCount\" " + RECORDS + where, args));
        String privateFields = scope.administrator() ? ",a.advertiser_id AS \"advertiserId\",merchant.website_name AS \"advertiserName\",b.media_amount AS \"mediaAmount\",b.platform_amount AS \"platformAmount\"" : "";
        args.put("limit",size); args.put("offset",(page-1)*size);
        var items = db.queryForList("""
            SELECT b.id,b.charged_at AS time,b.billing_type AS "billingType",b.result,
              a.id AS "adId",a.title,d.slot_id AS "slotId",slot.title AS "slotTitle",
              media.website_name AS "websiteName",d.media_site_id AS "mediaSiteId",
            """ + amount + " AS amount" + privateFields + " " + RECORDS + where + " ORDER BY b.charged_at DESC,b.id DESC LIMIT :limit OFFSET :offset",args);
        summary.put("items",items);
        return summary;
    }

    private StringBuilder statementWhere(Scope scope, Map<String,Object> args) {
        var where = new StringBuilder(" WHERE TRUE");
        if (scope.publisher()) condition(where,args,"s.kind='PUBLISHER' AND credential.site_id=:publisher","publisher",scope.media());
        else if (!scope.administrator()) condition(where,args,"s.kind='ADVERTISER' AND s.member_id=:owner","owner",scope.advertiser());
        return where;
    }

    public Map<String,Object> statements(Scope scope, ReportingFilter filter, String kind, Long member, int page, int size) {
        var args = new HashMap<String,Object>();
        var where = statementWhere(scope,args);
        condition(where,args,"s.statement_date>=:from","from",filter.from());
        condition(where,args,"s.statement_date<=:to","to",filter.to());
        condition(where,args,"s.kind=:kind","kind",kind);
        condition(where,args,"s.member_id=:member","member",member);
        var summary = new LinkedHashMap<>(db.queryForMap("SELECT count(*) AS total,coalesce(sum(s.amount),0) AS amount,"
            + "count(DISTINCT s.statement_date) AS days " + STATEMENTS + where,args));
        args.put("limit",size); args.put("offset",(page-1)*size);
        summary.put("items",db.queryForList("""
            SELECT s.id,to_char(s.statement_date,'YYYY-MM-DD') AS period,s.kind,s.member_id AS "memberId",s.amount,'SETTLED' AS status,
              m.website_name AS "websiteName",m.website_url AS "websiteUrl",account.username
            """ + STATEMENTS + where + " ORDER BY s.statement_date DESC,s.id DESC LIMIT :limit OFFSET :offset",args));
        return summary;
    }

    public Map<String,Object> statement(Scope scope, long id) {
        var args = new HashMap<String,Object>();
        var where = statementWhere(scope,args);
        condition(where,args,"s.id=:id","id",id);
        return db.queryForList("SELECT s.id,s.kind,s.member_id AS \"memberId\",to_char(s.statement_date,'YYYY-MM-DD') AS period,credential.site_id AS \"siteId\" " + STATEMENTS + where,args)
            .stream().findFirst().orElse(null);
    }

    private static void condition(StringBuilder where, Map<String,Object> args, String expression, String name, Object value) {
        if (value != null) { where.append(" AND ").append(expression); args.put(name,value); }
    }
}
