package com.adplatform.model;

import java.util.UUID;

public record AdSlot(long id, UUID siteId, String positionCode, String title, String format, String size, String status,
                     String websiteName, String websiteUrl, String publisherUsername, String positionName, String positionStatus) {
    public AdSlot(long id,UUID siteId,String positionCode,String title,String format,String size,String status,String websiteName,String websiteUrl,String publisherUsername) {
        this(id,siteId,positionCode,title,format,size,status,websiteName,websiteUrl,publisherUsername,null,null);
    }
    public AdSlot(long id, UUID siteId, String positionCode, String title, String format, String size, String status) {
        this(id, siteId, positionCode, title, format, size, status, null, null, null);
    }
    public String code() { return positionCode; }
}

