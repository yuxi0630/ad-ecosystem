package com.newsmedia.model;

import java.util.List;

public record Article(long id, String title, String category, String author, String publishedAt,
                      String cover, String summary, String body, String sourceName, String sourceUrl,
                      long viewCount, List<String> tags) {}

