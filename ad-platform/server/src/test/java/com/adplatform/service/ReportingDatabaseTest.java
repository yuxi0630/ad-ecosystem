package com.adplatform.service;

import com.adplatform.dao.AdDao;
import com.adplatform.dao.ReportingDao;
import com.adplatform.dao.FinanceDao;
import com.adplatform.dao.ReportingDao.Scope;
import com.adplatform.model.ReportingFilter;
import java.math.BigDecimal;
import java.nio.file.Files;
import java.nio.file.Path;
import java.sql.DriverManager;
import java.time.LocalDate;
import java.util.*;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.jdbc.datasource.DriverManagerDataSource;
import static org.junit.jupiter.api.Assertions.*;

@EnabledIfEnvironmentVariable(named = "RUN_REPORTING_DB_TEST", matches = "true")
class ReportingDatabaseTest {
    @Test void reportsAndStatementsPreserveHistoryAndEnforceRoleScope() throws Exception {
        String schema = "reporting_test_" + UUID.randomUUID().toString().replace("-", "");
        String url = System.getenv("REPORTING_TEST_DB_URL"), user = System.getenv("REPORTING_TEST_DB_USER");
        try (var connection = DriverManager.getConnection(url, user, ""); var control = connection.createStatement()) {
            control.execute("CREATE SCHEMA " + schema);
            try {
                var db = new JdbcTemplate(new DriverManagerDataSource(url + "?currentSchema=" + schema, user, ""));
                db.execute(Files.readString(Path.of("src/main/resources/schema.sql")));
                UUID shop = UUID.randomUUID(), media = UUID.randomUUID(), otherShop = UUID.randomUUID(), otherMedia = UUID.randomUUID();
                member(db, 1, "ADVERTISER", shop); member(db, 2, "PUBLISHER", media);
                member(db, 3, "ADVERTISER", otherShop); member(db, 4, "PUBLISHER", otherMedia);
                ad(db, 1, 1, shop); ad(db, 2, 3, otherShop); ad(db, 3, 1, shop);
                db.update("INSERT INTO ad_slots(id,site_id,code,title,format,size,status) VALUES(1,?,'feed','新闻信息流','信息流','600×300','ACTIVE'),(2,?,'feed','社媒信息流','信息流','600×300','ACTIVE')", media, otherMedia);
                delivery(db, 1, media, 1, 10, true); delivery(db, 2, otherMedia, 2, 20, false);
                var dao = new ReportingDao(new NamedParameterJdbcTemplate(db));
                var finance = new FinanceDao(new NamedParameterJdbcTemplate(db));
                var admin = new Scope(null, null, false, true);
                var advertiser = new Scope(1L, null, false, false);
                var publisher = new Scope(null, media, true, false);
                var filter = new ReportingFilter(LocalDate.of(2026, 12, 1), LocalDate.of(2026, 12, 1), null, null, null);
                var daily = dao.statistics(admin, filter, true).getFirst();
                assertEquals("2026-12-01", daily.get("date"));
                assertEquals(2, ((Number) daily.get("impressions")).intValue());
                assertEquals(1, ((Number) daily.get("clicks")).intValue());
                amount(daily, "spend", "30"); amount(daily, "revenue", "21");
                var own = dao.statistics(advertiser, filter, false);
                assertEquals(1, own.size());
                assertEquals("新闻信息流", own.getFirst().get("slotTitle"));
                assertEquals("网站2", own.getFirst().get("websiteName"));
                amount(own.getFirst(), "spend", "10"); amount(own.getFirst(), "revenue", "0");
                assertEquals("网站1", own.getFirst().get("advertiserName"));
                assertEquals(1, dao.statistics(admin, new ReportingFilter(filter.from(), filter.to(), null, null, null, 1L), false).size());
                assertTrue(dao.statistics(advertiser, new ReportingFilter(filter.from(), filter.to(), null, null, null, 3L), false).isEmpty());
                var allRecords = finance.records(admin, filter, null, 1, 1);
                assertEquals(2, ((Number)allRecords.get("total")).intValue());
                assertEquals(1, ((List<?>)allRecords.get("items")).size());
                amount(allRecords, "amount", "30");
                assertEquals(1, ((List<?>)finance.records(admin, filter, null, 2, 1).get("items")).size());
                assertTrue(((List<?>)finance.records(admin, filter, null, 3, 1).get("items")).isEmpty());
                assertEquals(1, ((Number)finance.records(advertiser,filter,null,1,10).get("total")).intValue());
                var ownMediaRecords = finance.records(publisher,filter,null,1,10);
                amount(ownMediaRecords,"amount","7");
                var ownMediaRecord = (Map<?,?>)((List<?>)ownMediaRecords.get("items")).getFirst();
                assertFalse(ownMediaRecord.containsKey("mediaAmount"));
                assertFalse(ownMediaRecord.containsKey("platformAmount"));
                assertFalse(ownMediaRecord.containsKey("advertiserId"));
                assertEquals(0, ((Number)finance.records(advertiser,new ReportingFilter(filter.from(),filter.to(),null,null,null,3L),null,1,10).get("total")).intValue());
                assertEquals(0, ((Number)finance.records(publisher,new ReportingFilter(filter.from(),filter.to(),null,otherMedia,null),null,1,10).get("total")).intValue());
                var mediaReport = dao.statistics(publisher, filter, false).getFirst();
                amount(mediaReport, "spend", "0"); amount(mediaReport, "revenue", "7");
                assertTrue(dao.statistics(publisher, new ReportingFilter(filter.from(), filter.to(), null, otherMedia, null), false).isEmpty());
                assertEquals(1, dao.charges(publisher, filter).size());
                amount(dao.charges(publisher, filter).getFirst(), "amount", "7");
                new AdDao(db).auditStatus(1, "DELETED", null);
                db.update("UPDATE ad_slots SET status='DISABLED',deleted_at=now() WHERE id=1");
                assertEquals(1, dao.statistics(advertiser, filter, false).size());
                assertEquals(4, dao.settle(LocalDate.of(2026, 12, 2)));
                assertEquals(0, dao.settle(LocalDate.of(2026, 12, 2)));
                assertEquals(4, dao.settlements(admin).size());
                assertEquals(1, dao.settlements(advertiser).size());
                assertEquals(1, dao.settlements(publisher).size());
                var statement = dao.settlements(publisher).getFirst();
                assertEquals("2026-12-01", statement.get("period"));
                assertEquals("PUBLISHER", statement.get("kind"));
                assertEquals("网站2", statement.get("websiteName"));
                assertEquals("user2", statement.get("username"));
                assertEquals("https://example.test", statement.get("websiteUrl"));
                amount(statement, "amount", "7");
                assertEquals(2, ((Number)finance.statements(admin,filter,"ADVERTISER",null,1,10).get("total")).intValue());
                assertEquals(2, ((Number)finance.statements(admin,filter,"PUBLISHER",null,1,10).get("total")).intValue());
                for (String kind : List.of("ADVERTISER", "PUBLISHER")) {
                    var statements = (List<?>)finance.statements(admin,filter,kind,null,1,10).get("items");
                    assertTrue(statements.stream().allMatch(row -> "https://example.test".equals(((Map<?,?>)row).get("websiteUrl"))));
                }
                assertEquals(0, ((Number)finance.statements(advertiser,filter,"PUBLISHER",null,1,10).get("total")).intValue());
                assertEquals(0, ((Number)finance.statements(publisher,filter,"ADVERTISER",null,1,10).get("total")).intValue());
                long statementId = ((Number)statement.get("id")).longValue();
                assertNotNull(finance.statement(publisher,statementId));
                assertEquals("2026-12-01",finance.statement(publisher,statementId).get("period"));
                assertNull(finance.statement(advertiser,statementId));
                assertNull(finance.statement(new Scope(null,otherMedia,true,false),statementId));
                assertEquals(2, ((List<?>)dao.options(advertiser).get("ads")).size());
                assertEquals(1, ((List<?>)dao.options(publisher).get("slots")).size());
                assertTrue(((List<?>)dao.options(advertiser).get("advertisers")).isEmpty());
                assertEquals(2, ((List<?>)dao.options(admin).get("advertisers")).size());
            } finally { control.execute("DROP SCHEMA " + schema + " CASCADE"); }
        }
    }

    private void member(JdbcTemplate db, int id, String role, UUID site) {
        db.update("INSERT INTO accounts(id,username,password_hash,role) VALUES(?,?,'unused',?)", id, "user" + id, role);
        db.update("INSERT INTO members(id,account_id,member_name,member_type,website_name,website_url) VALUES(?,?,?,?,?,'https://example.test')", id, id, "会员" + id, role, "网站" + id);
        db.update("INSERT INTO site_credentials(member_id,site_id,api_key,secret_ciphertext,status) VALUES(?,?,?,'unused','ACTIVE')", id, site, "key" + id);
    }
    private void ad(JdbcTemplate db, int id, int owner, UUID site) {
        db.update("INSERT INTO site_products(site_id,product_id,category,tags,target_url,promotable,version) VALUES(?,1,'test',ARRAY['tag'],'https://example.test/products/1',true,now()) ON CONFLICT DO NOTHING", site);
        db.update("""
            INSERT INTO ads(id,advertiser_id,site_id,product_id,title,description,image_url,target_url,category,tags,billing_type,
                unit_price,total_budget,start_time,end_time,audit_status,delivery_status)
            VALUES(?,?,?,1,'广告','文案','https://example.test/image','https://example.test/products/1','test',ARRAY['tag'],
                'CPC',1,100,'2026-12-01T00:00:00Z','2027-01-01T00:00:00Z','APPROVED','ACTIVE')
            """, id, owner, site);
    }
    private void delivery(JdbcTemplate db, int ad, UUID site, int slot, int amount, boolean clicked) {
        UUID id = UUID.randomUUID();
        db.update("INSERT INTO ad_delivery_records(id,ad_id,media_site_id,slot_id,billing_type,unit_price,media_share) VALUES(?,?,?,?,'CPC',1,.7)", id, ad, site, slot);
        db.update("INSERT INTO impression_records(delivery_id,event_id,occurred_at,received_at) VALUES(?,?,'2026-12-01T04:00:00Z','2026-12-01T04:00:00Z')", id, UUID.randomUUID());
        if (clicked) db.update("INSERT INTO click_records(delivery_id,event_id,occurred_at,received_at) VALUES(?,?,'2026-12-01T04:00:00Z','2026-12-01T04:00:00Z')", id, UUID.randomUUID());
        db.update("""
            INSERT INTO billing_records(delivery_id,event_id,billing_type,unit_price,media_share,attempted_amount,amount,media_amount,platform_amount,result,charged_at)
            VALUES(?,?,'CPC',1,.7,?,?,?,?, 'CHARGED','2026-12-01T04:00:00Z')
            """, id, UUID.randomUUID(), amount, amount, new BigDecimal(amount).multiply(new BigDecimal(".7")), new BigDecimal(amount).multiply(new BigDecimal(".3")));
    }
    private void amount(Map<String, Object> row, String key, String expected) {
        assertEquals(0, new BigDecimal(expected).compareTo(new BigDecimal(row.get(key).toString())), key);
    }
}
