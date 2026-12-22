package com.carerelay.service;

import com.carerelay.model.PermissionRule;
import com.carerelay.model.Person;
import com.carerelay.model.RecordType;
import com.carerelay.model.Role;
import com.carerelay.repository.PermissionRepository;
import com.carerelay.repository.PersonRepository;
import com.carerelay.util.DatabaseManager;
import com.carerelay.util.DateTimeUtil;
import com.carerelay.util.PermissionDeniedException;

import java.util.List;
import java.util.UUID;

public class AuthorizationService {
    public enum Action {
        VIEW, ACKNOWLEDGE, EDIT, COORDINATE
    }

    private final DatabaseManager db;
    private final PermissionRepository permissionRepository;
    private final PersonRepository personRepository;
    private final AuditService auditService;
    private final SessionContext session;

    public AuthorizationService(
            DatabaseManager db,
            PermissionRepository permissionRepository,
            PersonRepository personRepository,
            AuditService auditService,
            SessionContext session
    ) {
        this.db = db;
        this.permissionRepository = permissionRepository;
        this.personRepository = personRepository;
        this.auditService = auditService;
        this.session = session;
    }

    public void ensureDefaultPermissions(String personId) {
        String now = DateTimeUtil.nowIso();
        for (RecordType type : RecordType.values()) {
            for (Role role : Role.values()) {
                if (permissionRepository.find(personId, role, type).isPresent()) {
                    continue;
                }
                PermissionRule rule = defaultRule(personId, role, type, now);
                permissionRepository.upsert(rule);
            }
        }
    }

    public PermissionRule getRule(String personId, Role role, RecordType recordType) {
        return permissionRepository.find(personId, role, recordType)
                .orElseGet(() -> defaultRule(personId, role, recordType, DateTimeUtil.nowIso()));
    }

    public List<PermissionRule> getRulesForPerson(String personId) {
        require(personId, RecordType.PERMISSIONS, Action.VIEW);
        ensureDefaultPermissions(personId);
        return permissionRepository.findByPersonId(personId);
    }

    public boolean can(String personId, Role role, RecordType recordType, Action action) {
        PermissionRule rule = getRule(personId, role, recordType);
        return switch (action) {
            case VIEW -> rule.canView();
            case ACKNOWLEDGE -> rule.canAcknowledge();
            case EDIT -> rule.canEdit();
            case COORDINATE -> rule.canCoordinate();
        };
    }

    public void require(String personId, RecordType recordType, Action action) {
        Role active = session.getActiveRole();
        if (!canView(personId, recordType) || !can(personId, active, recordType, action)) {
            throw new PermissionDeniedException(
                    "Active demo role '" + active.getDisplayName() + "' is not permitted to "
                            + action.name().toLowerCase() + " " + recordType.getDisplayName().toLowerCase()
                            + " records. Switch roles or update permissions in Sharing & Permissions."
            );
        }
    }

    public boolean canView(String personId, RecordType type) {
        return personRepository.findById(personId).isPresent()
                && can(personId, session.getActiveRole(), RecordType.PERSON_PROFILE, Action.VIEW)
                && can(personId, session.getActiveRole(), type, Action.VIEW);
    }

    public boolean canReadArchivedHistory(String personId) {
        return isWorkspaceCoordinator() && personRepository.findById(personId).isEmpty();
    }

    public boolean isWorkspaceCoordinator() {
        return session.getActiveRole() == Role.CARE_COORDINATOR;
    }

    public void requireWorkspaceCoordinator() {
        if (!isWorkspaceCoordinator()) {
            throw new PermissionDeniedException("Only the Care Coordinator demo role can manage workspace data.");
        }
    }

    public PermissionRule updateRule(
            String personId,
            Role targetRole,
            RecordType recordType,
            boolean canView,
            boolean canAcknowledge,
            boolean canEdit,
            boolean canCoordinate
    ) {
        require(personId, RecordType.PERMISSIONS, Action.EDIT);
        String personName = personRepository.findById(personId).map(Person::fullName).orElse(personId);
        PermissionRule before = getRule(personId, targetRole, recordType);
        String now = DateTimeUtil.nowIso();
        PermissionRule updated = new PermissionRule(
                before.id(),
                personId,
                targetRole,
                recordType,
                canView,
                canAcknowledge,
                canEdit,
                canCoordinate,
                now
        );

        db.runInTransaction(conn -> {
            permissionRepository.upsert(updated);
            auditService.record(
                    personId,
                    personName,
                    session.getActorName(),
                    session.getActiveRole(),
                    "PERMISSION_CHANGED",
                    "Updated sharing permissions",
                    RecordType.PERMISSIONS.name(),
                    updated.id(),
                    flagsSummary(before),
                    flagsSummary(updated),
                    targetRole.getDisplayName() + " permissions for " + recordType.getDisplayName() + " updated.",
                    "CareRelay (local)",
                    true
            );
        });
        return updated;
    }

    private String flagsSummary(PermissionRule r) {
        return "view=" + r.canView() + ", ack=" + r.canAcknowledge()
                + ", edit=" + r.canEdit() + ", coord=" + r.canCoordinate();
    }

    private PermissionRule defaultRule(String personId, Role role, RecordType type, String now) {
        boolean view = true;
        boolean ack = false;
        boolean edit = false;
        boolean coord = false;

        switch (role) {
            case PATIENT -> {
                view = true;
                ack = (type == RecordType.CARE_PLAN || type == RecordType.MEDICATION_HANDOFF);
                edit = false;
                coord = false;
            }
            case CAREGIVER -> {
                view = true;
                ack = (type == RecordType.CARE_PLAN || type == RecordType.MEDICATION_HANDOFF);
                edit = (type == RecordType.PERSON_PROFILE);
                coord = (type == RecordType.FOLLOW_UP || type == RecordType.MEDICATION_HANDOFF);
            }
            case CLINICIAN -> {
                view = true;
                ack = (type == RecordType.CARE_PLAN || type == RecordType.MEDICATION_HANDOFF);
                edit = (type == RecordType.CARE_PLAN || type == RecordType.MEDICATION_HANDOFF
                        || type == RecordType.FOLLOW_UP || type == RecordType.PERSON_PROFILE);
                coord = (type == RecordType.FOLLOW_UP || type == RecordType.MEDICATION_HANDOFF);
            }
            case CARE_COORDINATOR -> {
                view = true;
                ack = (type == RecordType.CARE_PLAN || type == RecordType.MEDICATION_HANDOFF);
                edit = (type == RecordType.PERSON_PROFILE || type == RecordType.FOLLOW_UP
                        || type == RecordType.PERMISSIONS || type == RecordType.CARE_PLAN
                        || type == RecordType.MEDICATION_HANDOFF);
                coord = true;
            }
        }

        return new PermissionRule(
                "PRM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                personId,
                role,
                type,
                view,
                ack,
                edit,
                coord,
                now
        );
    }
}
