package com.carerelay.model;

public record AuditEvent(
        String id,
        String personId,
        String personName,
        String actorName,
        Role actorRole,
        String eventType,
        String action,
        String sourceRecordType,
        String sourceRecordId,
        String beforeRef,
        String afterRef,
        String summary,
        String sourceSystem,
        boolean demoData,
        String createdAt
) {
}
