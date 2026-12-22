package com.carerelay.model;

public enum Role {
    PATIENT("Patient", "Care recipient viewing shared plans and follow-ups."),
    CAREGIVER("Caregiver", "Family or home caregiver reviewing and acknowledging instructions."),
    CLINICIAN("Clinician", "Fictional clinic role supplying care-plan versions and handoffs."),
    CARE_COORDINATOR("Care Coordinator", "Coordinates follow-ups, acknowledgements, and sharing permissions.");

    private final String displayName;
    private final String description;

    Role(String displayName, String description) {
        this.displayName = displayName;
        this.description = description;
    }

    public String getDisplayName() {
        return displayName;
    }

    public String getDescription() {
        return description;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
