package com.adplatform.dao;

import com.adplatform.dto.ProductRequests.CatalogProduct;
import com.adplatform.dto.ProductRequests.ProductListing;
import java.time.OffsetDateTime;
import java.util.*;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.jdbc.core.RowMapper;
import org.springframework.stereotype.Repository;

@Repository
public class ProductCatalogDao {
    private static final RowMapper<CatalogProduct> PRODUCT = (rs, row) -> {
        var tags = rs.getArray("tags");
        try {
            return new CatalogProduct(rs.getLong("product_id"), rs.getString("category"),
                List.of((String[]) tags.getArray()), rs.getString("target_url"), rs.getBoolean("promotable"),
                rs.getObject("version", OffsetDateTime.class), rs.getString("name"),
                rs.getString("description"), rs.getString("image_url"), rs.getBoolean("deleted"));
        } finally { tags.free(); }
    };
    private final JdbcTemplate db;
    public ProductCatalogDao(JdbcTemplate db) { this.db = db; }

    public CatalogProduct product(UUID site, long product) {
        return db.query("SELECT * FROM site_products WHERE site_id=? AND product_id=?", PRODUCT, site, product)
            .stream().findFirst().orElse(null);
    }

    public void catalog(UUID site, CatalogProduct product) {
        db.update("""
            INSERT INTO site_products(site_id,product_id,category,tags,target_url,promotable,version,name,description,image_url,deleted)
            VALUES (?,?,?,?,?,?,?,?,?,?,?) ON CONFLICT(site_id,product_id) DO UPDATE
            SET category=excluded.category,tags=excluded.tags,target_url=excluded.target_url,
                promotable=excluded.promotable,version=excluded.version,
                name=excluded.name,description=excluded.description,image_url=excluded.image_url,deleted=excluded.deleted
            WHERE site_products.version <= excluded.version AND NOT site_products.deleted
            """, site, product.productId(), product.category(), product.tags().toArray(String[]::new),
                 product.targetUrl(), product.promotable(), product.version(), product.name(), product.description(),
                 product.imageUrl(), product.deleted());
    }

    public List<ProductListing> products(UUID site) {
        return db.query("SELECT * FROM site_products WHERE site_id=? AND NOT deleted ORDER BY product_id DESC",
            (rs, row) -> new ProductListing(PRODUCT.mapRow(rs, row), rs.getObject("bound_at") != null), site);
    }

    public boolean bound(UUID site, long product) {
        return Boolean.TRUE.equals(db.queryForObject("""
            SELECT EXISTS(SELECT 1 FROM site_products WHERE site_id=? AND product_id=? AND bound_at IS NOT NULL)
            """, Boolean.class, site, product));
    }

    public void bind(UUID site, long product) {
        db.update("UPDATE site_products SET bound_at=COALESCE(bound_at,now()) WHERE site_id=? AND product_id=?", site, product);
    }
}
