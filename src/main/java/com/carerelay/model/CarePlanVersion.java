package com.carerelay.model;

public record CarePlanVersion(
        String id,
        String personId,
        int versionNumber,
        String title,
        String source,
        String authorName,
        Role authorRole,
        String dailySupportSection,
        String appointmentsSection,
        String contactsSection,
        String additionalNotes,
        String changeSummary,
        boolean demoData,
        String createdAt
) {
    public String versionLabel() {
        return "v" + versionNumber;
    }

    @Override
    public String toString() {
        return "Version " + versionNumber + " — " + title;
    }
}
