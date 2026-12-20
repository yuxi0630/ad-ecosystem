package com.ecommerce.model;

import java.math.BigDecimal;
import java.util.List;

public record Product(long id, long merchantId, String merchant, String name, BigDecimal price,
                      String category, List<String> tags, String description, String imageUrl, String status,
                      java.time.OffsetDateTime version, String sourceUrl, String photoCredit,
                      String photoSourceUrl, String photoLicenseUrl, String brand, String shopName,
                      BigDecimal listPrice, Integer salesCount, Integer stock, List<String> specifications) {}

