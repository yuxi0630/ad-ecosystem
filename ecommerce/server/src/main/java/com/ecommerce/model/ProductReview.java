package com.ecommerce.model;

import java.time.LocalDate;

public record ProductReview(int id, String nickname, int rating, String body, LocalDate publishedAt) {}
