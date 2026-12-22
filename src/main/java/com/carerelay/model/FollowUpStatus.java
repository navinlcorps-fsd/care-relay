package com.carerelay.model;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public enum FollowUpStatus {
    NEEDS_SCHEDULING("Needs Scheduling"),
    CONTACT_IN_PROGRESS("Contact in Progress"),
    CONFIRMED("Confirmed"),
    COMPLETED("Completed"),
    CANCELLED("Cancelled");

    private static final Map<FollowUpStatus, Set<FollowUpStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(FollowUpStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(NEEDS_SCHEDULING, EnumSet.of(CONTACT_IN_PROGRESS, CONFIRMED, CANCELLED));
        ALLOWED_TRANSITIONS.put(CONTACT_IN_PROGRESS, EnumSet.of(CONFIRMED, NEEDS_SCHEDULING, CANCELLED));
        ALLOWED_TRANSITIONS.put(CONFIRMED, EnumSet.of(COMPLETED, CONTACT_IN_PROGRESS, CANCELLED));
        ALLOWED_TRANSITIONS.put(COMPLETED, EnumSet.noneOf(FollowUpStatus.class));
        ALLOWED_TRANSITIONS.put(CANCELLED, EnumSet.of(NEEDS_SCHEDULING));
    }

    private final String displayName;

    FollowUpStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean canTransitionTo(FollowUpStatus target) {
        if (target == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(this, EnumSet.noneOf(FollowUpStatus.class)).contains(target);
    }

    public boolean isTerminal() {
        return this == COMPLETED || this == CANCELLED;
    }

    @Override
    public String toString() {
        return displayName;
    }
}
