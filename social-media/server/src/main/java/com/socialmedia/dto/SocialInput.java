package com.socialmedia.dto;

import jakarta.validation.constraints.*;
import jakarta.validation.Valid;

public final class SocialInput {
    private SocialInput() {}
    public record Login(@NotBlank @Size(max = 24) String username, @NotBlank @Size(max = 72) String password) {}
    public record Registration(@NotBlank @Pattern(regexp = "[a-zA-Z0-9_]{3,24}") String username,
                               @NotBlank @Size(min = 6, max = 72) String password,
                               @NotBlank @Size(max = 24) String nickname,
                               @NotNull @Valid RegistrationContact contact,
                               @AssertTrue(message="请勾选个性化广告授权后注册") boolean advertisingAuthorized) {}
    public record Profile(@NotBlank @Size(max = 24) String name, @NotNull @Size(max = 100) String bio) {}
    public record Post(@NotBlank @Size(max = 500) String body, @NotBlank @Size(max = 60) String category,
                       @Size(max = 1_400_000) String cover) {}
    public record Comment(@Positive long postId, @NotBlank @Size(max = 300) String body) {}
    public record Reaction(@NotBlank @Pattern(regexp = "liked|saved") String kind, boolean active) {}
}

