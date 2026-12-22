package com.ecommerce.dto;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;
import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.List;

public final class ShopRequests {
    private ShopRequests() {}

    public record Login(@NotBlank @Size(max = 64) String username,
                        @NotBlank @Size(max = 72) String password) {}
    public record Registration(@NotBlank @Pattern(regexp = "[a-zA-Z0-9_]{3,64}") String username,
                               @NotBlank @Size(min = 6, max = 72) String password,
                               @NotNull @Valid RegistrationContact contact) {}
    public record Profile(@NotBlank @Size(max = 80) String nickname) {}
    public record Name(@NotBlank @Size(max = 60) String name) {}
    public record Status(@NotBlank @Pattern(regexp = "ON_SHELF|OFF_SHELF") String status) {}
    public record AdInput(@NotNull java.util.UUID requestId, @Positive long productId,
                          @NotBlank @Size(max = 160) String title, @NotBlank @Size(max = 6000) String description,
                          @NotBlank @Size(max = 1000) String imageUrl,
                          @NotBlank @Pattern(regexp = "CPM|CPC") String billingType,
                          @NotNull @Positive @Digits(integer = 10, fraction = 4) BigDecimal unitPrice,
                          @NotNull @Positive @Digits(integer = 12, fraction = 2) BigDecimal totalBudget,
                          OffsetDateTime startTime, OffsetDateTime endTime) {}
    public record ProductInput(@NotBlank @Size(max = 160) String name,
                               @NotNull @PositiveOrZero @Digits(integer = 14, fraction = 2) BigDecimal price,
                               @NotBlank @Size(max = 60) String category,
                               @NotNull @Size(max = 30) List<@NotBlank @Size(max = 60) String> tags,
                               @NotBlank @Size(max = 6000) String description,
                               @NotBlank @Size(max = 1000) String imageUrl,
                               @NotBlank @Pattern(regexp = "ON_SHELF|OFF_SHELF") String status) {}
}

