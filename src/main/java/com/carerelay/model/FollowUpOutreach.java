package com.carerelay.model;

public record FollowUpOutreach(
        String id,
        String followUpId,
        String actorName,
        Role actorRole,
        String channel,
        String summary,
        String responseNote,
        String createdAt
) {
}
