package com.carerelay.service;

import com.carerelay.model.CareCircleMember;
import com.carerelay.model.CarePlanAcknowledgement;
import com.carerelay.model.CarePlanVersion;
import com.carerelay.model.Person;
import com.carerelay.model.RecordType;
import com.carerelay.repository.CareCircleRepository;
import com.carerelay.repository.CarePlanRepository;
import com.carerelay.repository.PersonRepository;
import com.carerelay.util.DatabaseManager;
import com.carerelay.util.DateTimeUtil;
import com.carerelay.util.TextDiffUtil;
import com.carerelay.util.ValidationException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class CarePlanService {
    private final DatabaseManager db;
    private final CarePlanRepository carePlanRepository;
    private final CareCircleRepository careCircleRepository;
    private final PersonRepository personRepository;
    private final AuthorizationService auth;
    private final AuditService auditService;
    private final SessionContext session;

    public CarePlanService(
            DatabaseManager db,
            CarePlanRepository carePlanRepository,
            CareCircleRepository careCircleRepository,
            PersonRepository personRepository,
            AuthorizationService auth,
            AuditService auditService,
            SessionContext session
    ) {
        this.db = db;
        this.carePlanRepository = carePlanRepository;
        this.careCircleRepository = careCircleRepository;
        this.personRepository = personRepository;
        this.auth = auth;
        this.auditService = auditService;
        this.session = session;
    }

    public List<CarePlanVersion> listVersions(String personId) {
        auth.require(personId, RecordType.CARE_PLAN, AuthorizationService.Action.VIEW);
        return carePlanRepository.findVersionsByPersonId(personId);
    }

    public Optional<CarePlanVersion> getLatestVersion(String personId) {
        auth.require(personId, RecordType.CARE_PLAN, AuthorizationService.Action.VIEW);
        return carePlanRepository.findLatestVersion(personId);
    }

    public List<CarePlanAcknowledgement> listAcknowledgements(String versionId) {
        var version = carePlanRepository.findVersionById(versionId).orElseThrow(() -> new ValidationException("Care plan not found."));
        auth.require(version.personId(), RecordType.CARE_PLAN, AuthorizationService.Action.VIEW);
        return carePlanRepository.findAcknowledgementsByVersionId(versionId);
    }

    public CarePlanVersion createNewVersion(
            String personId,
            String title,
            String source,
            String dailySupportSection,
            String appointmentsSection,
            String contactsSection,
            String additionalNotes,
            String changeSummary
    ) {
        auth.require(personId, RecordType.CARE_PLAN, AuthorizationService.Action.EDIT);
        Person person = personRepository.findById(personId)
                .orElseThrow(() -> new ValidationException("Person not found."));
        String safeTitle = DateTimeUtil.requireNonBlank(title, "Care plan title");
        String safeSource = DateTimeUtil.requireNonBlank(source, "Instruction source");
        String safeDaily = DateTimeUtil.requireNonBlank(dailySupportSection, "Daily support section");
        String now = DateTimeUtil.nowIso();

        return db.inTransaction(conn -> {
            Optional<CarePlanVersion> previous = carePlanRepository.findLatestVersion(personId);
            int nextNum = carePlanRepository.nextVersionNumber(personId);
            String versionId = "CP-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

            CarePlanVersion newVersion = new CarePlanVersion(
                    versionId,
                    personId,
                    nextNum,
                    safeTitle,
                    safeSource,
                    session.getActorName(),
                    session.getActiveRole(),
                    safeDaily,
                    DateTimeUtil.safeTrim(appointmentsSection),
                    DateTimeUtil.safeTrim(contactsSection),
                    DateTimeUtil.safeTrim(additionalNotes),
                    DateTimeUtil.safeTrim(changeSummary).isEmpty()
                            ? (previous.isPresent() ? "Updated clinician-provided instructions" : "Initial care plan recorded")
                            : changeSummary.trim(),
                    person.demoData(),
                    now
            );

            carePlanRepository.insertVersion(newVersion);

            List<CareCircleMember> members = careCircleRepository.findByPersonId(personId);
            for (CareCircleMember m : members) {
                if (!m.active()) continue;
                carePlanRepository.insertAcknowledgement(new CarePlanAcknowledgement(
                        "ACK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                        versionId,
                        personId,
                        m.id(),
                        m.memberName(),
                        m.role(),
                        false,
                        "",
                        null
                ));
            }

            auditService.record(
                    personId,
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "CARE_PLAN_VERSION_CREATED",
                    previous.isPresent() ? "Shared updated care plan (" + newVersion.versionLabel() + ")" : "Created initial care plan (v1)",
                    RecordType.CARE_PLAN.name(),
                    versionId,
                    previous.map(v -> v.versionLabel() + " (" + v.id() + ")").orElse("none"),
                    newVersion.versionLabel() + " (" + versionId + ")",
                    "Saved care plan " + newVersion.versionLabel() + " from " + safeSource + ". Prior versions preserved.",
                    safeSource,
                    person.demoData()
            );

            return newVersion;
        });
    }

    public CarePlanAcknowledgement recordAcknowledgement(String versionId, String memberId, String note) {
        CarePlanVersion version = carePlanRepository.findVersionById(versionId)
                .orElseThrow(() -> new ValidationException("Care plan version not found."));
        auth.require(version.personId(), RecordType.CARE_PLAN, AuthorizationService.Action.ACKNOWLEDGE);
        Person person = personRepository.findById(version.personId())
                .orElseThrow(() -> new ValidationException("Person not found."));

        CarePlanAcknowledgement existing = carePlanRepository.findAcknowledgementByVersionAndMember(versionId, memberId)
                .orElseThrow(() -> new ValidationException("Care-circle acknowledgement slot not found for this member."));

        if (!canRecordAcknowledgement(existing)) {
            throw new com.carerelay.util.PermissionDeniedException("Only the matching demo role or a delegated Care Coordinator can record this member acknowledgement.");
        }
        DateTimeUtil.requireNonBlank(note, "Acknowledgement / delegation note");
        if (existing.acknowledged()) {
            throw new ValidationException(existing.memberName() + " has already acknowledged " + version.versionLabel() + ".");
        }

        String now = DateTimeUtil.nowIso();
        CarePlanAcknowledgement updated = new CarePlanAcknowledgement(
                existing.id(),
                existing.planVersionId(),
                existing.personId(),
                existing.memberId(),
                existing.memberName(),
                existing.memberRole(),
                true,
                DateTimeUtil.safeTrim(note),
                now
        );

        db.runInTransaction(conn -> {
            carePlanRepository.updateAcknowledgement(updated);
            auditService.record(
                    version.personId(),
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "CARE_PLAN_ACKNOWLEDGED",
                    "Care plan acknowledged (" + version.versionLabel() + ")",
                    RecordType.CARE_PLAN.name(),
                    versionId,
                    "Pending",
                    "Acknowledged",
                    session.getActorName() + " recorded acknowledgement for " + updated.memberName() + " (" + updated.memberRole().getDisplayName() + ") on care plan "
                            + version.versionLabel() + (updated.note().isEmpty() ? "." : " — Note: " + updated.note()),
                    "CareRelay (local)",
                    version.demoData()
            );
        });
        return updated;
    }

    public boolean canRecordAcknowledgement(CarePlanAcknowledgement ack) {
        return auth.canView(ack.personId(), RecordType.CARE_PLAN)
                && auth.can(ack.personId(), session.getActiveRole(), RecordType.CARE_PLAN, AuthorizationService.Action.ACKNOWLEDGE)
                && (session.getActiveRole() == ack.memberRole() || auth.isWorkspaceCoordinator());
    }

    public List<TextDiffUtil.SectionDiff> compareVersions(CarePlanVersion before, CarePlanVersion after) {
        auth.require(after.personId(), RecordType.CARE_PLAN, AuthorizationService.Action.VIEW);
        if (before != null) auth.require(before.personId(), RecordType.CARE_PLAN, AuthorizationService.Action.VIEW);
        String bDaily = before == null ? "" : before.dailySupportSection();
        String bAppt = before == null ? "" : before.appointmentsSection();
        String bContacts = before == null ? "" : before.contactsSection();
        String bNotes = before == null ? "" : before.additionalNotes();

        return List.of(
                TextDiffUtil.diffSection("Daily Support", bDaily, after.dailySupportSection()),
                TextDiffUtil.diffSection("Appointments", bAppt, after.appointmentsSection()),
                TextDiffUtil.diffSection("Contacts", bContacts, after.contactsSection()),
                TextDiffUtil.diffSection("Additional Notes", bNotes, after.additionalNotes())
        );
    }
}
