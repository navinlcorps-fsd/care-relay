package com.carerelay.model;

public record MedicationHandoff(
        String id,
        String personId,
        String medicationLabel,
        String source,
        String receivedAt,
        String effectiveDate,
        String priorInstruction,
        String updatedInstruction,
        HandoffStatus status,
        String clarificationNote,
        String acknowledgedBy,
        String acknowledgedAt,
        String sharedWithHomeBy,
        String sharedWithHomeAt,
        boolean demoData,
        String updatedAt
) {
}
