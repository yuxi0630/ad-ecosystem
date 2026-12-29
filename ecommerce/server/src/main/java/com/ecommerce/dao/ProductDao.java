package com.ecommerce.dao;

import com.ecommerce.dto.ShopRequests.ProductInput;
import com.ecommerce.model.Product;
import com.ecommerce.model.ProductReview;
import java.util.*;
import org.springframework.jdbc.core.*;
import org.springframework.stereotype.Repository;

@Repository
public class ProductDao {
    private static final int CATALOG_SYNC_REVISION = 2;
    private static final String SELECT = """
        SELECT p.*, u.nickname AS merchant, ARRAY(SELECT t.tag FROM product_tags t
            WHERE t.product_id = p.id ORDER BY t.tag) AS tags,
            m.brand,m.shop_name,m.list_price,m.sales_count,m.stock,m.specifications
        FROM products p JOIN users u ON u.id = p.merchant_id
        LEFT JOIN product_merchandising m ON m.product_id=p.id
        """;
    private static final RowMapper<Product> ROW = (rs, row) -> {
        var sqlArray = rs.getArray("tags");
        var specs = rs.getArray("specifications");
        try {
            return new Product(rs.getLong("id"), rs.getLong("merchant_id"), rs.getString("merchant"),
                rs.getString("name"), rs.getBigDecimal("price"), rs.getString("category"),
                List.of((String[]) sqlArray.getArray()), rs.getString("description"),
                rs.getString("image_url"), rs.getString("status"), rs.getObject("updated_at", java.time.OffsetDateTime.class),
                rs.getString("source_url"), rs.getString("photo_credit"), rs.getString("photo_source_url"),
                rs.getString("photo_license_url"), rs.getString("brand"), rs.getString("shop_name"),
                rs.getBigDecimal("list_price"), rs.getObject("sales_count", Integer.class),
                rs.getObject("stock", Integer.class), specs == null ? List.of() : List.of((String[]) specs.getArray()));
        } finally {
            sqlArray.free();
            if (specs != null) specs.free();
        }
    };

    private final JdbcTemplate db;
    public ProductDao(JdbcTemplate db) { this.db = db; }

    public void assignSystemCatalog(long operatorId) {
        db.update("""
            UPDATE products p
            SET merchant_id=?, synced_version=NULL,
                updated_at=GREATEST(clock_timestamp(),p.updated_at+interval '1 microsecond')
            FROM users u
            WHERE p.merchant_id=u.id AND u.username='@qiwu-catalog'
                AND NOT u.login_enabled AND p.seed_key IS NOT NULL
            """, operatorId);
    }

    public List<ProductReview> reviews(long product) {
        return db.query("""
            SELECT r.review_no,r.nickname,r.rating,r.body,r.published_at
            FROM product_reviews r JOIN products p ON p.id=r.product_id
            WHERE p.id=? AND p.status='ON_SHELF' ORDER BY r.published_at DESC,r.review_no
            """, (rs,row) -> new ProductReview(rs.getInt("review_no"), rs.getString("nickname"),
            rs.getInt("rating"), rs.getString("body"), rs.getObject("published_at", java.time.LocalDate.class)), product);
    }

    public List<Product> list(Long merchant) {
        if (merchant == null) return db.query(SELECT + " WHERE p.status='ON_SHELF' ORDER BY p.id", ROW);
        return db.query(SELECT + " WHERE p.merchant_id=? AND p.status<>'DELETED' ORDER BY p.id", ROW, merchant);
    }

    public Product visible(long id) {
        return db.query(SELECT + " WHERE p.id=? AND p.status='ON_SHELF'", ROW, id)
            .stream().findFirst().orElse(null);
    }

    public List<Product> favorites(long user) {
        return db.query(SELECT + " JOIN product_favorites f ON f.product_id=p.id WHERE f.user_id=? AND f.active AND p.status<>'DELETED' ORDER BY f.saved_at DESC,p.id DESC", ROW, user);
    }

    public Product own(long id, long merchant) {
        return db.query(SELECT + " WHERE p.id=? AND p.merchant_id=? AND p.status<>'DELETED'", ROW, id, merchant)
            .stream().findFirst().orElse(null);
    }

    public long insert(long merchant, ProductInput input) {
        long id = db.queryForObject("""
            INSERT INTO products(merchant_id,name,price,category,description,image_url,status)
            VALUES (?,?,?,?,?,?,?) RETURNING id
            """, Long.class, merchant, input.name(), input.price(), input.category(), input.description(),
                input.imageUrl(), input.status());
        replaceTags(id, input.tags());
        return id;
    }

    public boolean update(long id, long owner, ProductInput input) {
        int changed = db.update("""
            UPDATE products SET name=?, price=?, category=?, description=?, image_url=?, status=?, updated_at=GREATEST(clock_timestamp(),updated_at+interval '1 microsecond')
            WHERE id=? AND merchant_id=? AND status<>'DELETED'
            """, input.name(), input.price(), input.category(), input.description(), input.imageUrl(), input.status(), id, owner);
        if (changed == 1) replaceTags(id, input.tags());
        return changed == 1;
    }

    public boolean status(long id, long owner, String status) {
        return db.update("""
            UPDATE products SET status=?, updated_at=GREATEST(clock_timestamp(),updated_at+interval '1 microsecond') WHERE id=? AND merchant_id=? AND status<>'DELETED'
            """, status, id, owner) == 1;
    }

    private void replaceTags(long id, List<String> tags) {
        db.update("DELETE FROM product_tags WHERE product_id=?", id);
        db.batchUpdate("INSERT INTO product_tags(product_id,tag) VALUES (?,?)",
            tags.stream().map(tag -> new Object[]{id, tag}).toList());
    }

    public List<Product> pendingSync(String merchant, String target) {
        return db.query(SELECT + """
            WHERE u.username=? AND (p.synced_version IS NULL OR p.synced_version < p.updated_at
                OR p.catalog_sync_revision < 1 OR p.synced_target IS DISTINCT FROM ?
                OR (p.status='DELETED' AND p.catalog_sync_revision < ?))
            ORDER BY p.updated_at,p.id LIMIT 20
            """, ROW, merchant, target, CATALOG_SYNC_REVISION);
    }

    public void synced(long id, java.time.OffsetDateTime version, String target) {
        db.update("UPDATE products SET synced_version=?,catalog_sync_revision=?,synced_target=? WHERE id=? AND updated_at=?",
            version, CATALOG_SYNC_REVISION, target, id, version);
    }

    public List<String> categories() {
        return db.queryForList("SELECT name FROM categories ORDER BY name", String.class);
    }

    public List<String> tags() {
        return db.queryForList("SELECT name FROM tags ORDER BY name", String.class);
    }

    public void addCategory(String name) {
        db.update("INSERT INTO categories(name) VALUES (?)", name);
    }

    public void addTag(String name) {
        db.update("INSERT INTO tags(name) VALUES (?)", name);
    }
}

