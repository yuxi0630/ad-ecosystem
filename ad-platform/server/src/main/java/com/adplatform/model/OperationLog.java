package com.adplatform.model;

import java.time.OffsetDateTime;

public record OperationLog(long id, Long operatorId, String operator, String operatorRole,
                           String module, String action, String targetId, String description,
                           String result, String traceId, OffsetDateTime time) {}

