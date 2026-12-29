package com.adplatform.dto;

import jakarta.validation.constraints.*;
import java.time.OffsetDateTime;
import java.util.List;

public final class ProductRequests {
    private ProductRequests() {}

    public record CatalogProduct(@Positive long productId, @NotBlank @Size(max = 60) String category,
                                 @NotNull @Size(max = 30) List<@NotBlank @Size(max = 60) String> tags,
                                 @NotBlank @Size(max = 1000) String targetUrl, boolean promotable,
                                 @NotNull OffsetDateTime version,
                                 @Size(max = 160) String name, @Size(max = 6000) String description,
                                 @Size(max = 1000) String imageUrl, boolean deleted) {}
    public record ProductListing(CatalogProduct product, boolean bound) {}
}
