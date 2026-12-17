package com.adplatform.model;

/** Database entity. */
public record Account(
  long id,
  String username,
  @com.fasterxml.jackson.annotation.JsonIgnore String passwordHash,
  String role,
  String status,
  java.time.OffsetDateTime createdAt
) {
  @Override
  public String toString() {
    return (
      "Account[id=" +
      id +
      ", username=" +
      username +
      ", role=" +
      role +
      ", status=" +
      status +
      "]"
    );
  }
}
