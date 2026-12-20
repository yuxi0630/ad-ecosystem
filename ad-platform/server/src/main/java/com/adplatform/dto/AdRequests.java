package com.adplatform.dto;

import jakarta.validation.constraints.*;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;

public final class AdRequests {
    private AdRequests() {}
    public record Creative(@NotBlank @Size(max = 160) String title, @NotBlank @Size(max = 6000) String description,
                           @NotBlank @Size(max = 1000) String imageUrl, @Positive long productId,
                           @NotBlank @Pattern(regexp = "CPM|CPC") String billingType,
                           @NotNull @Positive @Digits(integer = 10, fraction = 4) BigDecimal unitPrice,
                           @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal totalBudget,
                           OffsetDateTime startTime, OffsetDateTime endTime,
                           @Pattern(regexp = "responsive|banner|sidebar|feed") String slotFormat,
                           @Pattern(regexp = "[1-9][0-9]{0,3}[×x][1-9][0-9]{0,3}") String creativeSize) {}
    public record CatalogProduct(@Positive long productId, @NotBlank @Size(max = 60) String category,
                                 @NotNull @Size(max = 30) List<@NotBlank @Size(max = 60) String> tags,
                                 @NotBlank @Size(max = 1000) String targetUrl, boolean promotable,
                                 @NotNull OffsetDateTime version) {}
    public record Submission(@NotNull UUID requestId, @NotNull @jakarta.validation.Valid CatalogProduct product,
                             @NotNull @jakarta.validation.Valid Creative creative) {}
    public record Review(@NotBlank @Pattern(regexp = "APPROVED|REJECTED") String result,
                         @Size(max = 1000) String reason) {}
    public record Delivery(@NotBlank @Pattern(regexp = "ACTIVE|PAUSED") String status) {}
}

