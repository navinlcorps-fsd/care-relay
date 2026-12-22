package com.carerelay.service;

import com.carerelay.model.HandoffComment;
import com.carerelay.model.HandoffStatus;
import com.carerelay.model.MedicationHandoff;
import com.carerelay.model.Person;
import com.carerelay.model.RecordType;
import com.carerelay.repository.MedicationHandoffRepository;
import com.carerelay.repository.PersonRepository;
import com.carerelay.util.DatabaseManager;
import com.carerelay.util.DateTimeUtil;
import com.carerelay.util.ValidationException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class MedicationHandoffService {
    private final DatabaseManager db;
    private final MedicationHandoffRepository handoffRepository;
    private final PersonRepository personRepository;
    private final AuthorizationService auth;
    private final AuditService auditService;
    private final SessionContext session;

    public MedicationHandoffService(
            DatabaseManager db,
            MedicationHandoffRepository handoffRepository,
            PersonRepository personRepository,
            AuthorizationService auth,
            AuditService auditService,
            SessionContext session
    ) {
        this.db = db;
        this.handoffRepository = handoffRepository;
        this.personRepository = personRepository;
        this.auth = auth;
        this.auditService = auditService;
        this.session = session;
    }

    public List<MedicationHandoff> listAll() {
        return handoffRepository.findAll().stream().filter(v -> auth.canView(v.personId(), RecordType.MEDICATION_HANDOFF)).toList();
    }

    public List<MedicationHandoff> listByPerson(String personId) {
        auth.require(personId, RecordType.MEDICATION_HANDOFF, AuthorizationService.Action.VIEW);
        return handoffRepository.findByPersonId(personId);
    }

    public List<MedicationHandoff> listByStatus(HandoffStatus status) {
        return listAll().stream().filter(v -> status == null || v.status() == status).toList();
    }

    public Optional<MedicationHandoff> findById(String id) {
        var found = handoffRepository.findById(id);
        found.ifPresent(v -> auth.require(v.personId(), RecordType.MEDICATION_HANDOFF, AuthorizationService.Action.VIEW));
        return found;
    }

    public List<HandoffComment> listComments(String handoffId) {
        findById(handoffId).orElseThrow(() -> new ValidationException("Handoff not found."));
        return handoffRepository.findCommentsByHandoffId(handoffId);
    }

    public MedicationHandoff createHandoff(
            String personId,
            String medicationLabel,
            String source,
            String effectiveDate,
            String priorInstruction,
            String updatedInstruction,
            HandoffStatus initialStatus
    ) {
        auth.require(personId, RecordType.MEDICATION_HANDOFF, AuthorizationService.Action.EDIT);
        Person person = personRepository.findById(personId)
                .orElseThrow(() -> new ValidationException("Person not found."));

        String label = DateTimeUtil.requireNonBlank(medicationLabel, "Fictional medication label");
        String safeSource = DateTimeUtil.requireNonBlank(source, "Clinician source");
        String safeEffective = DateTimeUtil.requireNonBlank(effectiveDate, "Effective date");
        String safePrior = DateTimeUtil.requireNonBlank(priorInstruction, "Prior instruction");
        String safeUpdated = DateTimeUtil.requireNonBlank(updatedInstruction, "Updated instruction");
        HandoffStatus status = initialStatus == null ? HandoffStatus.RECEIVED : initialStatus;
        if (status != HandoffStatus.RECEIVED && status != HandoffStatus.NEEDS_REVIEW) {
            throw new ValidationException("New handoffs must start in Received or Needs Review status.");
        }

        String now = DateTimeUtil.nowIso();
        String id = "HOF-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        MedicationHandoff handoff = new MedicationHandoff(
                id,
                personId,
                label,
                safeSource,
                now,
                safeEffective,
                safePrior,
                safeUpdated,
                status,
                "",
                null,
                null,
                null,
                null,
                person.demoData(),
                now
        );

        db.runInTransaction(conn -> {
            handoffRepository.insert(handoff);
            auditService.record(
                    personId,
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "HANDOFF_CREATED",
                    "Medication handoff recorded",
                    RecordType.MEDICATION_HANDOFF.name(),
                    id,
                    "",
                    status.getDisplayName(),
                    "Recorded fictional handoff '" + label + "' from " + safeSource + " (exact text preserved).",
                    safeSource,
                    person.demoData()
            );
        });
        return handoff;
    }

    public MedicationHandoff markNeedsReview(String handoffId, String note) {
        return transition(handoffId, HandoffStatus.NEEDS_REVIEW, AuthorizationService.Action.COORDINATE,
                "Marked for review", note, false, false);
    }

    public MedicationHandoff requestClarification(String handoffId, String clarificationNote) {
        String note = DateTimeUtil.requireNonBlank(clarificationNote, "Clarification note");
        return transition(handoffId, HandoffStatus.CLARIFICATION_REQUESTED, AuthorizationService.Action.ACKNOWLEDGE,
                "Clarification requested", note, false, false);
    }

    public MedicationHandoff acknowledgeReceipt(String handoffId, String note) {
        return transition(handoffId, HandoffStatus.ACKNOWLEDGED, AuthorizationService.Action.ACKNOWLEDGE,
                "Receipt acknowledged", note, true, false);
    }

    public MedicationHandoff markSharedWithHome(String handoffId, String note) {
        return transition(handoffId, HandoffStatus.SHARED_WITH_HOME, AuthorizationService.Action.COORDINATE,
                "Shared with home", note, false, true);
    }

    private MedicationHandoff transition(
            String handoffId,
            HandoffStatus target,
            AuthorizationService.Action requiredAction,
            String actionLabel,
            String note,
            boolean markAck,
            boolean markShared
    ) {
        MedicationHandoff existing = handoffRepository.findById(handoffId)
                .orElseThrow(() -> new ValidationException("Medication handoff not found."));
        auth.require(existing.personId(), RecordType.MEDICATION_HANDOFF, requiredAction);

        if (!existing.status().canTransitionTo(target)) {
            throw new ValidationException(
                    "Invalid handoff status transition: cannot move from '" + existing.status().getDisplayName()
                            + "' to '" + target.getDisplayName() + "'."
            );
        }

        Person person = personRepository.findById(existing.personId())
                .orElseThrow(() -> new ValidationException("Person not found."));
        String now = DateTimeUtil.nowIso();
        String safeNote = DateTimeUtil.safeTrim(note);

        MedicationHandoff updated = new MedicationHandoff(
                existing.id(),
                existing.personId(),
                existing.medicationLabel(),
                existing.source(),
                existing.receivedAt(),
                existing.effectiveDate(),
                existing.priorInstruction(),
                existing.updatedInstruction(),
                target,
                target == HandoffStatus.CLARIFICATION_REQUESTED ? safeNote : existing.clarificationNote(),
                markAck ? session.getActorName() : existing.acknowledgedBy(),
                markAck ? now : existing.acknowledgedAt(),
                markShared ? session.getActorName() : existing.sharedWithHomeBy(),
                markShared ? now : existing.sharedWithHomeAt(),
                existing.demoData(),
                now
        );

        db.runInTransaction(conn -> {
            handoffRepository.update(updated);
            if (!safeNote.isEmpty()) {
                handoffRepository.insertComment(new HandoffComment(
                        "HCM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                        handoffId,
                        session.getActorName(),
                        session.getActiveRole(),
                        safeNote,
                        now
                ));
            }
            auditService.record(
                    existing.personId(),
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "HANDOFF_STATUS_CHANGED",
                    actionLabel + " (" + existing.medicationLabel() + ")",
                    RecordType.MEDICATION_HANDOFF.name(),
                    handoffId,
                    existing.status().getDisplayName(),
                    target.getDisplayName(),
                    actionLabel + " for '" + existing.medicationLabel() + "'"
                            + (safeNote.isEmpty() ? "." : " — " + safeNote),
                    "CareRelay (local)",
                    existing.demoData()
            );
        });
        return updated;
    }

    public HandoffComment addComment(String handoffId, String commentText) {
        MedicationHandoff existing = handoffRepository.findById(handoffId)
                .orElseThrow(() -> new ValidationException("Medication handoff not found."));
        auth.require(existing.personId(), RecordType.MEDICATION_HANDOFF, AuthorizationService.Action.VIEW);
        String text = DateTimeUtil.requireNonBlank(commentText, "Comment text");
        Person person = personRepository.findById(existing.personId())
                .orElseThrow(() -> new ValidationException("Person not found."));
        String now = DateTimeUtil.nowIso();

        HandoffComment comment = new HandoffComment(
                "HCM-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                handoffId,
                session.getActorName(),
                session.getActiveRole(),
                text,
                now
        );

        db.runInTransaction(conn -> {
            handoffRepository.insertComment(comment);
            auditService.record(
                    existing.personId(),
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "HANDOFF_COMMENT_ADDED",
                    "Added coordination note to handoff",
                    RecordType.MEDICATION_HANDOFF.name(),
                    handoffId,
                    "",
                    comment.id(),
                    "Note added on '" + existing.medicationLabel() + "'.",
                    "CareRelay (local)",
                    existing.demoData()
            );
        });
        return comment;
    }
}
