package com.adplatform.model;

import java.util.UUID;

public record SignedSite(long memberId, UUID siteId, String memberType, String websiteUrl) {}

