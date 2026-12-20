package com.adplatform.model;

import java.math.BigDecimal;
import java.time.OffsetDateTime;
import java.util.*;

public record Ad(long id, long advertiserId, UUID siteId, long productId, String title, String description,
                 String imageUrl, String targetUrl, String category, List<String> tags, String billingType,
                 BigDecimal unitPrice, BigDecimal totalBudget, BigDecimal spentAmount, OffsetDateTime startTime,
                 OffsetDateTime endTime, String auditStatus, String deliveryStatus, String reason, String slotFormat, String creativeSize) {}

