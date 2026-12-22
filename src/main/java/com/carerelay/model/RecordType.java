package com.carerelay.model;

public enum RecordType {
    CARE_PLAN("Care Plan"),
    MEDICATION_HANDOFF("Medication Handoff"),
    FOLLOW_UP("Follow-up Task"),
    PERSON_PROFILE("Person Profile"),
    PERMISSIONS("Sharing Permissions");

    private final String displayName;

    RecordType(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
