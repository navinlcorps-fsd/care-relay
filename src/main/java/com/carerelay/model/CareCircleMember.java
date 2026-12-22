package com.carerelay.model;

public record CareCircleMember(
        String id,
        String personId,
        String memberName,
        Role role,
        String relationshipLabel,
        String contactPreference,
        boolean active
) {
    public String initials() {
        if (memberName == null || memberName.isBlank()) {
            return "?";
        }
        String[] parts = memberName.trim().split("\\s+");
        if (parts.length == 1) {
            return parts[0].substring(0, Math.min(2, parts[0].length())).toUpperCase();
        }
        return ("" + parts[0].charAt(0) + parts[parts.length - 1].charAt(0)).toUpperCase();
    }
}
