package com.adplatform.model;

import java.time.LocalDate;
import java.util.UUID;

public record ReportingFilter(LocalDate from, LocalDate to, Long ad, UUID media, Long slot, Long advertiser) {
    public ReportingFilter(LocalDate from, LocalDate to, Long ad, UUID media, Long slot) {
        this(from, to, ad, media, slot, null);
    }
}
