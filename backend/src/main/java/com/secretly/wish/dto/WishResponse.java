package com.secretly.wish.dto;

import java.time.Instant;
import java.util.UUID;

public record WishResponse(
        UUID id,
        String name,
        String description,
        boolean hasImage,
        Instant createdAt,
        Instant updatedAt) {
}