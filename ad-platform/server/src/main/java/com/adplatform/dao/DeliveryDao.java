package com.adplatform.dao;

import com.adplatform.model.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class DeliveryDao {
    private final JdbcTemplate db;
    private static final RowMapper<AdSlot> SLOT = (rs, row) -> new AdSlot(rs.getLong("id"),
        rs.getObject("site_id", UUID.class), rs.getString("code"), rs.getString("title"), rs.getString("format"),
        rs.getString("size"), rs.getString("status"), rs.getString("website_name"), rs.getString("website_url"), rs.getString("publisher_username"),rs.getString("position_name"),rs.getString("position_status"));
    private static final String SLOT_SELECT = """
        SELECT s.*,m.website_name,m.website_url,a.username AS publisher_username,
            (SELECT name FROM media_reserved_positions WHERE site_id=s.site_id AND code=s.code) AS position_name,
            (SELECT status FROM media_reserved_positions WHERE site_id=s.site_id AND code=s.code) AS position_status FROM ad_slots s
        JOIN site_credentials c ON c.site_id=s.site_id JOIN members m ON m.id=c.member_id
        JOIN accounts a ON a.id=m.account_id
        """;
    public record Candidate(long id, UUID siteId, long productId, String title, String description, String imageUrl,
                            String targetUrl, String category, Set<String> tags, String billingType, BigDecimal unitPrice,
                            long impressions, long clicks) {}

    public DeliveryDao(JdbcTemplate db) { this.db = db; }

    public UUID publisherSite(long memberId) {
        return db.query("""
            SELECT c.site_id FROM site_credentials c JOIN members m ON m.id=c.member_id
            JOIN accounts a ON a.id=m.account_id
            WHERE c.member_id=? AND c.status='ACTIVE' AND a.role='PUBLISHER'
              AND m.status='ACTIVE' AND m.review_status='APPROVED'
            """, (rs,r) -> rs.getObject(1, UUID.class), memberId).stream().findFirst().orElse(null);
    }

    public boolean publisherSite(UUID site) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM site_credentials c JOIN members m ON m.id=c.member_id
            JOIN accounts a ON a.id=m.account_id WHERE c.site_id=? AND c.status='ACTIVE'
            AND a.role='PUBLISHER' AND m.status='ACTIVE' AND m.review_status='APPROVED' AND a.status='ACTIVE')
            """, Boolean.class, site));
    }

    public List<AdSlot> slots(UUID site) {
        if (site == null) return db.query(SLOT_SELECT + " WHERE s.deleted_at IS NULL ORDER BY s.id DESC", SLOT);
        return db.query(SLOT_SELECT + " WHERE s.site_id=? AND s.deleted_at IS NULL ORDER BY s.id DESC", SLOT, site);
    }

    public String publisherWebsite(UUID site) {
        return db.query("SELECT m.website_url FROM site_credentials c JOIN members m ON m.id=c.member_id WHERE c.site_id=?",
            (rs, row) -> rs.getString(1), site).stream().findFirst().orElse(null);
    }

    public AdSlot slot(UUID site, String code) {
        return db.query(SLOT_SELECT + " WHERE s.site_id=? AND s.code=? AND s.status='ACTIVE' AND s.deleted_at IS NULL", SLOT, site, code)
            .stream().findFirst().orElse(null);
    }

    public AdSlot slot(long id) {
        return db.query(SLOT_SELECT + " WHERE s.id=? AND s.deleted_at IS NULL", SLOT, id).stream().findFirst().orElse(null);
    }

    public AdSlot activeSlot(UUID site,long id) {
        return db.query(SLOT_SELECT + """
             JOIN media_reserved_positions p ON p.site_id=s.site_id AND p.code=s.code
             JOIN media_position_snapshots snapshot ON snapshot.site_id=s.site_id
             WHERE s.id=? AND s.site_id=? AND s.deleted_at IS NULL AND s.status='ACTIVE' AND p.status='ACTIVE'
             AND snapshot.api_key=c.api_key AND snapshot.synced_at>now()-interval '5 minutes'
            """,SLOT,id,site).stream().findFirst().orElse(null);
    }

    public long insertSlot(UUID site, String code, String title, String format, String size, String status) {
        return db.queryForObject("""
            INSERT INTO ad_slots(site_id,code,title,format,size,status) VALUES (?,?,?,?,?,?) RETURNING id
            """, Long.class, site, code, title, format, size, status);
    }

    public boolean updateSlot(long id, UUID site, String code, String title, String format, String size, String status) {
        return db.update("UPDATE ad_slots SET code=?,title=?,format=?,size=?,status=? WHERE id=? AND site_id=? AND deleted_at IS NULL",
            code,title,format,size,status,id,site) == 1;
    }

    public boolean deleteSlot(long id, UUID site) {
        return db.update("UPDATE ad_slots SET status='DISABLED',deleted_at=now() WHERE id=? AND site_id=? AND deleted_at IS NULL", id, site) == 1;
    }

    public List<Candidate> eligible(OffsetDateTime now, AdSlot slot) {
        return db.query("""
            SELECT a.id,a.site_id,a.product_id,a.title,a.description,a.image_url,a.target_url,a.category,
                a.tags,a.billing_type,a.unit_price,
                (SELECT count(*) FROM impression_records i JOIN ad_delivery_records d ON d.id=i.delivery_id WHERE d.ad_id=a.id) AS impressions,
                (SELECT count(*) FROM click_records c JOIN ad_delivery_records d ON d.id=c.delivery_id WHERE d.ad_id=a.id) AS clicks
            FROM ads a
            JOIN members m ON m.id=a.advertiser_id JOIN accounts u ON u.id=m.account_id
            JOIN site_credentials c ON c.site_id=a.site_id
            JOIN site_products p ON p.site_id=a.site_id AND p.product_id=a.product_id
            WHERE a.audit_status='APPROVED' AND a.delivery_status='ACTIVE' AND a.start_time<=? AND a.end_time>?
                AND m.status='ACTIVE' AND m.review_status='APPROVED' AND u.status='ACTIVE' AND c.status='ACTIVE'
                AND p.promotable AND a.target_url=p.target_url
                AND (a.slot_format='responsive' OR a.slot_format=?) AND (a.creative_size IS NULL OR a.creative_size=?)
                AND a.total_budget-a.spent_amount >= CASE WHEN a.billing_type='CPM' THEN a.unit_price/1000 ELSE a.unit_price END
            """, (rs,row) -> {
                var tags = rs.getArray("tags");
                try {
                    return new Candidate(rs.getLong("id"), rs.getObject("site_id", UUID.class), rs.getLong("product_id"),
                        rs.getString("title"), rs.getString("description"), rs.getString("image_url"), rs.getString("target_url"),
                        rs.getString("category"), Set.of((String[]) tags.getArray()), rs.getString("billing_type"),
                        rs.getBigDecimal("unit_price"), rs.getLong("impressions"), rs.getLong("clicks"));
                } finally { tags.free(); }
            }, now, now, switch(slot.format()) { case "横幅" -> "banner"; case "侧边栏" -> "sidebar"; default -> "feed"; }, slot.size().replace('x', '×'));
    }

    public void delivered(UUID delivery, Candidate ad, AdSlot slot, UUID visitor, BigDecimal share) {
        db.update("""
            INSERT INTO ad_delivery_records(id,ad_id,media_site_id,slot_id,visitor_id,billing_type,unit_price,media_share)
            VALUES (?,?,?,?,?,?,?,?)
            """, delivery, ad.id(), slot.siteId(), slot.id(), visitor, ad.billingType(), ad.unitPrice(), share);
    }
}

