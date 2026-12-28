package com.adplatform.model;

import java.time.OffsetDateTime;
import java.util.*;

public record BrowseEvent(UUID siteId, long productId, String category, List<String> tags, OffsetDateTime time, String eventType, boolean active) {
    public BrowseEvent(UUID siteId,long productId,String category,List<String> tags,OffsetDateTime time,String eventType) {
        this(siteId,productId,category,tags,time,eventType,true);
    }
    public BrowseEvent(UUID siteId,long productId,String category,List<String> tags,OffsetDateTime time) {
        this(siteId,productId,category,tags,time,"BROWSE");
    }
}

