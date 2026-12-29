package com.socialmedia.model;

import java.time.OffsetDateTime;
import java.util.List;

public final class SocialModels {
    private SocialModels() {}
    public record User(long id, String username, String nickname, String bio, String role) {}
    public record Account(User user, String passwordHash) {}
    public record Post(long id, Long ownerId, String title, String category, String author, String publishedAt,
                       String cover, String summary, String body, String sourceUrl, List<String> tags,
                       long likeCount, long saveCount, String authorBio, boolean hidden) {}
    public record Comment(long id, long postId, long ownerId, String author, String body, OffsetDateTime createdAt, boolean hidden) {}
    public record Image(String contentType, byte[] bytes) {}
    public record Reaction(boolean liked, boolean saved) {}
}

