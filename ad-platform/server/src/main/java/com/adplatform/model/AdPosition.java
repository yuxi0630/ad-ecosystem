package com.adplatform.model;

/** A position read from the media-owned catalog. */
public record AdPosition(String positionCode,String name,String format,String size,String mountPoint,String status) {
    public AdPosition(String positionCode,String name,String format,String size) {
        this(positionCode,name,format,size,positionCode,"ACTIVE");
    }
}
