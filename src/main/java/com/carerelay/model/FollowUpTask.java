package com.carerelay.model;

import java.time.LocalDate;

public record FollowUpTask(
        String id,
        String personId,
        String title,
        String clinicSource,
        String requestDescription,
        String ownerName,
        Role ownerRole,
        LocalDate dueDate,
        String contactMethod,
        FollowUpStatus status,
        String confirmationDetails,
        String latestOutreachNote,
        boolean demoData,
        String createdAt,
        String updatedAt
) {
    public boolean isOverdue(LocalDate today) {
        if (dueDate == null || status == null || status.isTerminal()) {
            return false;
        }
        return dueDate.isBefore(today);
    }
}
