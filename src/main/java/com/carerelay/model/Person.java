package com.carerelay.model;

public record Person(
        String id,
        String fullName,
        String relationshipTag,
        String preferredContactMethod,
        String preferredLanguage,
        String homeContactWindow,
        String accessibilityNote,
        String primaryClinicRef,
        String nextAppointmentLabel,
        boolean demoData,
        String createdAt,
        String updatedAt
) {
    public String initials() {
        if (fullName == null || fullName.isBlank()) {
            return "?";
        }
        String[] parts = fullName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }

    @Override
    public String toString() {
        return fullName;
    }
}
