package com.adplatform.model;

import java.time.OffsetDateTime;
import java.util.*;

public record BrowseEvent(UUID siteId, long productId, String category, List<String> tags, OffsetDateTime time) {}

