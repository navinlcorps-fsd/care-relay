package com.carerelay.service;

import com.carerelay.model.Role;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Local demonstration role simulator.
 * NOT production authentication or security.
 */
public class SessionContext {
    private volatile Role activeRole;
    private volatile String actorName;
    private final List<Runnable> listeners = new CopyOnWriteArrayList<>();

    public SessionContext() {
        this(Role.CARE_COORDINATOR, defaultNameFor(Role.CARE_COORDINATOR));
    }

    public SessionContext(Role initialRole, String actorName) {
        this.activeRole = initialRole;
        this.actorName = actorName;
    }

    public Role getActiveRole() {
        return activeRole;
    }

    public String getActorName() {
        return actorName;
    }

    public void switchRole(Role role) {
        if (role == null) {
            return;
        }
        this.activeRole = role;
        this.actorName = defaultNameFor(role);
        notifyListeners();
    }

    public void switchRole(Role role, String customActorName) {
        if (role == null) {
            return;
        }
        this.activeRole = role;
        this.actorName = (customActorName == null || customActorName.isBlank())
                ? defaultNameFor(role)
                : customActorName.trim();
        notifyListeners();
    }

    public void addChangeListener(Runnable listener) {
        listeners.add(listener);
    }

    private void notifyListeners() {
        for (Runnable r : listeners) {
            r.run();
        }
    }

    public static String defaultNameFor(Role role) {
        return switch (role) {
            case PATIENT -> "Evelyn Carter (Patient Demo)";
            case CAREGIVER -> "Maya Carter (Caregiver Demo)";
            case CLINICIAN -> "Dr. Park (Clinician Demo)";
            case CARE_COORDINATOR -> "Jordan Patel (Coordinator Demo)";
        };
    }
}
