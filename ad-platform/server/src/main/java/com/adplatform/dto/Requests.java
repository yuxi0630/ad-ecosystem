package com.adplatform.dto;

import jakarta.validation.constraints.*;

public final class Requests {

  public record Login(@NotBlank String username, @NotBlank String password) {}

  public record Application(
    @NotBlank @Size(max = 160) String memberName,
    @NotBlank @Size(max = 160) String websiteName,
    @NotBlank
    @Size(max = 500)
    @Pattern(regexp = "https?://[^\\s/]+.*")
    String websiteUrl,
    @NotBlank @Size(max = 80) String contactName,
    @NotBlank @Size(max = 160) String contactInfo
  ) {}

  public record Registration(
    @NotBlank @Pattern(regexp = "[A-Za-z0-9_]{3,64}") String username,
    @NotBlank @Size(min = 6, max = 72) String password,
    @NotNull @Pattern(regexp = "ADVERTISER|PUBLISHER") String role,
    @NotNull @jakarta.validation.Valid Application application
  ) {}

  public record Review(
    @NotNull @Pattern(regexp = "APPROVED|REJECTED") String result,
    @Size(max = 1000) String reason
  ) {}

  public record Status(
    @NotNull @Pattern(regexp = "ACTIVE|DISABLED") String status
  ) {}

  public record Password(
    @NotBlank String currentPassword,
    @NotBlank @Size(min = 6, max = 72) String newPassword
  ) {}
}
