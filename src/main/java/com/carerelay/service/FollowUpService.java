package com.carerelay.service;

import com.carerelay.model.FollowUpOutreach;
import com.carerelay.model.FollowUpStatus;
import com.carerelay.model.FollowUpTask;
import com.carerelay.model.Person;
import com.carerelay.model.RecordType;
import com.carerelay.model.Role;
import com.carerelay.repository.FollowUpRepository;
import com.carerelay.repository.PersonRepository;
import com.carerelay.util.DatabaseManager;
import com.carerelay.util.DateTimeUtil;
import com.carerelay.util.ValidationException;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class FollowUpService {
    private final DatabaseManager db;
    private final FollowUpRepository followUpRepository;
    private final PersonRepository personRepository;
    private final AuthorizationService auth;
    private final AuditService auditService;
    private final SessionContext session;

    public FollowUpService(
            DatabaseManager db,
            FollowUpRepository followUpRepository,
            PersonRepository personRepository,
            AuthorizationService auth,
            AuditService auditService,
            SessionContext session
    ) {
        this.db = db;
        this.followUpRepository = followUpRepository;
        this.personRepository = personRepository;
        this.auth = auth;
        this.auditService = auditService;
        this.session = session;
    }

    public List<FollowUpTask> listAll() {
        return followUpRepository.findAll().stream().filter(v -> auth.canView(v.personId(), RecordType.FOLLOW_UP))
                .sorted(java.util.Comparator.comparing((FollowUpTask f) -> f.status().isTerminal()).thenComparing(FollowUpTask::dueDate).thenComparing(FollowUpTask::id)).toList();
    }

    public List<FollowUpTask> listByPerson(String personId) {
        auth.require(personId, RecordType.FOLLOW_UP, AuthorizationService.Action.VIEW);
        return followUpRepository.findByPersonId(personId);
    }

    public Optional<FollowUpTask> findById(String id) {
        var found = followUpRepository.findById(id);
        found.ifPresent(v -> auth.require(v.personId(), RecordType.FOLLOW_UP, AuthorizationService.Action.VIEW));
        return found;
    }

    public List<FollowUpOutreach> listOutreach(String followUpId) {
        findById(followUpId).orElseThrow(() -> new ValidationException("Follow-up not found."));
        return followUpRepository.findOutreachByFollowUpId(followUpId);
    }

    public FollowUpTask createFollowUp(
            String personId,
            String title,
            String clinicSource,
            String requestDescription,
            String ownerName,
            Role ownerRole,
            LocalDate dueDate,
            String contactMethod
    ) {
        auth.require(personId, RecordType.FOLLOW_UP, AuthorizationService.Action.COORDINATE);
        Person person = personRepository.findById(personId)
                .orElseThrow(() -> new ValidationException("Person not found."));
        String safeTitle = DateTimeUtil.requireNonBlank(title, "Follow-up title");
        String safeSource = DateTimeUtil.requireNonBlank(clinicSource, "Clinic source");
        String safeOwner = DateTimeUtil.requireNonBlank(ownerName, "Owner name");
        if (dueDate == null) {
            throw new ValidationException("Due date is required.");
        }
        String safeMethod = DateTimeUtil.requireNonBlank(contactMethod, "Contact method");
        Role role = ownerRole == null ? Role.CARE_COORDINATOR : ownerRole;
        String now = DateTimeUtil.nowIso();
        String id = "FUP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        FollowUpTask task = new FollowUpTask(
                id,
                personId,
                safeTitle,
                safeSource,
                DateTimeUtil.safeTrim(requestDescription).isEmpty() ? safeTitle : requestDescription.trim(),
                safeOwner,
                role,
                dueDate,
                safeMethod,
                FollowUpStatus.NEEDS_SCHEDULING,
                "",
                "",
                person.demoData(),
                now,
                now
        );

        db.runInTransaction(conn -> {
            followUpRepository.insert(task);
            auditService.record(
                    personId,
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "FOLLOW_UP_CREATED",
                    "Follow-up request recorded",
                    RecordType.FOLLOW_UP.name(),
                    id,
                    "",
                    FollowUpStatus.NEEDS_SCHEDULING.getDisplayName(),
                    "Created follow-up '" + safeTitle + "' assigned to " + safeOwner + " (due " + dueDate + ").",
                    safeSource,
                    person.demoData()
            );
        });
        return task;
    }

    public FollowUpTask logOutreach(String followUpId, String channel, String summary, String responseNote) {
        FollowUpTask existing = followUpRepository.findById(followUpId)
                .orElseThrow(() -> new ValidationException("Follow-up task not found."));
        auth.require(existing.personId(), RecordType.FOLLOW_UP, AuthorizationService.Action.COORDINATE);
        if (existing.status().isTerminal()) throw new ValidationException("Reopen a cancelled follow-up before logging outreach. Completed follow-ups are read-only for outreach.");
        String safeSummary = DateTimeUtil.requireNonBlank(summary, "Outreach summary");
        String safeChannel = DateTimeUtil.safeTrim(channel).isEmpty() ? existing.contactMethod() : channel.trim();
        Person person = personRepository.findById(existing.personId())
                .orElseThrow(() -> new ValidationException("Person not found."));
        String now = DateTimeUtil.nowIso();

        FollowUpStatus nextStatus = existing.status() == FollowUpStatus.NEEDS_SCHEDULING
                ? FollowUpStatus.CONTACT_IN_PROGRESS
                : existing.status();

        FollowUpTask updated = new FollowUpTask(
                existing.id(), existing.personId(), existing.title(), existing.clinicSource(),
                existing.requestDescription(), existing.ownerName(), existing.ownerRole(),
                existing.dueDate(), safeChannel, nextStatus, existing.confirmationDetails(),
                safeSummary, existing.demoData(), existing.createdAt(), now
        );

        FollowUpOutreach entry = new FollowUpOutreach(
                "OUT-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                followUpId,
                session.getActorName(),
                session.getActiveRole(),
                safeChannel,
                safeSummary,
                DateTimeUtil.safeTrim(responseNote),
                now
        );

        db.runInTransaction(conn -> {
            followUpRepository.insertOutreach(entry);
            followUpRepository.update(updated);
            auditService.record(
                    existing.personId(),
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "FOLLOW_UP_OUTREACH_LOGGED",
                    "Outreach logged (" + safeChannel + ")",
                    RecordType.FOLLOW_UP.name(),
                    followUpId,
                    existing.status().getDisplayName(),
                    nextStatus.getDisplayName(),
                    "Logged outreach on '" + existing.title() + "': " + safeSummary,
                    "CareRelay (local)",
                    existing.demoData()
            );
        });
        return updated;
    }

    public FollowUpTask reassignOwner(String followUpId, String newOwnerName, Role newOwnerRole) {
        FollowUpTask existing = followUpRepository.findById(followUpId)
                .orElseThrow(() -> new ValidationException("Follow-up task not found."));
        auth.require(existing.personId(), RecordType.FOLLOW_UP, AuthorizationService.Action.COORDINATE);
        String owner = DateTimeUtil.requireNonBlank(newOwnerName, "New owner name");
        Role role = newOwnerRole == null ? existing.ownerRole() : newOwnerRole;
        Person person = personRepository.findById(existing.personId())
                .orElseThrow(() -> new ValidationException("Person not found."));
        String now = DateTimeUtil.nowIso();

        FollowUpTask updated = new FollowUpTask(
                existing.id(), existing.personId(), existing.title(), existing.clinicSource(),
                existing.requestDescription(), owner, role, existing.dueDate(), existing.contactMethod(),
                existing.status(), existing.confirmationDetails(), existing.latestOutreachNote(),
                existing.demoData(), existing.createdAt(), now
        );

        db.runInTransaction(conn -> {
            followUpRepository.update(updated);
            auditService.record(
                    existing.personId(),
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "FOLLOW_UP_UPDATED",
                    "Reassigned follow-up owner",
                    RecordType.FOLLOW_UP.name(),
                    followUpId,
                    existing.ownerName(),
                    owner,
                    "Reassigned '" + existing.title() + "' from " + existing.ownerName() + " to " + owner + ".",
                    "CareRelay (local)",
                    existing.demoData()
            );
        });
        return updated;
    }

    public FollowUpTask confirm(String followUpId, String confirmationDetails) {
        String details = DateTimeUtil.requireNonBlank(confirmationDetails, "Confirmation details");
        return transition(followUpId, FollowUpStatus.CONFIRMED, "Follow-up confirmed", details, details);
    }

    public FollowUpTask complete(String followUpId, String note) {
        return transition(followUpId, FollowUpStatus.COMPLETED, "Follow-up completed", null, note);
    }

    public FollowUpTask cancel(String followUpId, String reason) {
        String safeReason = DateTimeUtil.requireNonBlank(reason, "Cancellation reason");
        return transition(followUpId, FollowUpStatus.CANCELLED, "Follow-up cancelled", null, safeReason);
    }

    public FollowUpTask reopen(String followUpId, String note) {
        return transition(followUpId, FollowUpStatus.NEEDS_SCHEDULING, "Follow-up reopened", "", note);
    }

    private FollowUpTask transition(
            String followUpId,
            FollowUpStatus target,
            String actionLabel,
            String confirmationDetailsOverride,
            String note
    ) {
        FollowUpTask existing = followUpRepository.findById(followUpId)
                .orElseThrow(() -> new ValidationException("Follow-up task not found."));
        auth.require(existing.personId(), RecordType.FOLLOW_UP, AuthorizationService.Action.COORDINATE);

        if (!existing.status().canTransitionTo(target)) {
            throw new ValidationException(
                    "Invalid follow-up transition: cannot move from '" + existing.status().getDisplayName()
                            + "' to '" + target.getDisplayName() + "'."
            );
        }

        Person person = personRepository.findById(existing.personId())
                .orElseThrow(() -> new ValidationException("Person not found."));
        String now = DateTimeUtil.nowIso();
        String safeNote = DateTimeUtil.safeTrim(note);

        FollowUpTask updated = new FollowUpTask(
                existing.id(),
                existing.personId(),
                existing.title(),
                existing.clinicSource(),
                existing.requestDescription(),
                existing.ownerName(),
                existing.ownerRole(),
                existing.dueDate(),
                existing.contactMethod(),
                target,
                confirmationDetailsOverride != null ? confirmationDetailsOverride : existing.confirmationDetails(),
                safeNote.isEmpty() ? existing.latestOutreachNote() : safeNote,
                existing.demoData(),
                existing.createdAt(),
                now
        );

        db.runInTransaction(conn -> {
            followUpRepository.update(updated);
            auditService.record(
                    existing.personId(),
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "FOLLOW_UP_STATUS_CHANGED",
                    actionLabel,
                    RecordType.FOLLOW_UP.name(),
                    followUpId,
                    existing.status().getDisplayName(),
                    target.getDisplayName(),
                    actionLabel + " for '" + existing.title() + "'" + (safeNote.isEmpty() ? "." : " — " + safeNote),
                    "CareRelay (local)",
                    existing.demoData()
            );
        });
        return updated;
    }
}
