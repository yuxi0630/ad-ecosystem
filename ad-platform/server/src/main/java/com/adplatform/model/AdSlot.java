package com.adplatform.model;

import java.util.UUID;

public record AdSlot(long id, UUID siteId, String positionCode, String title, String format, String size, String status) {
    public String code() { return positionCode; }
}

