package com.carerelay.model;

import java.util.EnumMap;
import java.util.EnumSet;
import java.util.Map;
import java.util.Set;

public enum HandoffStatus {
    RECEIVED("Received"),
    NEEDS_REVIEW("Needs Review"),
    CLARIFICATION_REQUESTED("Clarification Requested"),
    ACKNOWLEDGED("Acknowledged"),
    SHARED_WITH_HOME("Shared With Home");

    private static final Map<HandoffStatus, Set<HandoffStatus>> ALLOWED_TRANSITIONS = new EnumMap<>(HandoffStatus.class);

    static {
        ALLOWED_TRANSITIONS.put(RECEIVED, EnumSet.of(NEEDS_REVIEW, CLARIFICATION_REQUESTED, ACKNOWLEDGED));
        ALLOWED_TRANSITIONS.put(NEEDS_REVIEW, EnumSet.of(CLARIFICATION_REQUESTED, ACKNOWLEDGED));
        ALLOWED_TRANSITIONS.put(CLARIFICATION_REQUESTED, EnumSet.of(NEEDS_REVIEW, ACKNOWLEDGED));
        ALLOWED_TRANSITIONS.put(ACKNOWLEDGED, EnumSet.of(SHARED_WITH_HOME));
        ALLOWED_TRANSITIONS.put(SHARED_WITH_HOME, EnumSet.noneOf(HandoffStatus.class));
    }

    private final String displayName;

    HandoffStatus(String displayName) {
        this.displayName = displayName;
    }

    public String getDisplayName() {
        return displayName;
    }

    public boolean canTransitionTo(HandoffStatus target) {
        if (target == null) {
            return false;
        }
        return ALLOWED_TRANSITIONS.getOrDefault(this, EnumSet.noneOf(HandoffStatus.class)).contains(target);
    }

    public Set<HandoffStatus> allowedTargets() {
        return EnumSet.copyOf(ALLOWED_TRANSITIONS.getOrDefault(this, EnumSet.noneOf(HandoffStatus.class)));
    }

    @Override
    public String toString() {
        return displayName;
    }
}
