package com.carerelay.model;

public record PermissionRule(
        String id,
        String personId,
        Role role,
        RecordType recordType,
        boolean canView,
        boolean canAcknowledge,
        boolean canEdit,
        boolean canCoordinate,
        String updatedAt
) {
}
