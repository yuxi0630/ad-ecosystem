package com.adplatform.model;

/** Database entity. */
public record Member(
  long id,
  long accountId,
  String memberName,
  String memberType,
  String websiteName,
  String websiteUrl,
  String contactName,
  String contactInfo,
  String reviewStatus,
  String status,
  String rejectionReason,
  Long reviewedBy,
  java.time.OffsetDateTime reviewedAt,
  java.time.OffsetDateTime createdAt,
  java.time.OffsetDateTime updatedAt
) {}
