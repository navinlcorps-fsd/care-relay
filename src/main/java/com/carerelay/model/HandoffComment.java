package com.carerelay.model;

public record HandoffComment(
        String id,
        String handoffId,
        String authorName,
        Role authorRole,
        String commentText,
        String createdAt
) {
}
