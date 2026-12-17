package com.adplatform.model;

/** Database credential metadata; secret is deliberately excluded. */
public record SiteCredential(
  @com.fasterxml.jackson.annotation.JsonProperty("site_id")
  java.util.UUID siteId,
  @com.fasterxml.jackson.annotation.JsonProperty("api_key") String apiKey,
  String status,
  @com.fasterxml.jackson.annotation.JsonProperty("created_at")
  java.time.OffsetDateTime createdAt,
  @com.fasterxml.jackson.annotation.JsonProperty("updated_at")
  java.time.OffsetDateTime updatedAt
) {}
