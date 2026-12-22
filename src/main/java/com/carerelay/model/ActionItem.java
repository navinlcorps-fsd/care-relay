package com.carerelay.model;

public record ActionItem(
        String id,
        String category,
        String urgency,
        String personId,
        String personName,
        String title,
        String description,
        String actionLabel,
        String targetPage,
        String targetRecordId
) {
}
