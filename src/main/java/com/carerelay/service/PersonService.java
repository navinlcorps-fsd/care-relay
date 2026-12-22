package com.carerelay.service;

import com.carerelay.model.CareCircleMember;
import com.carerelay.model.Person;
import com.carerelay.model.RecordType;
import com.carerelay.model.Role;
import com.carerelay.repository.CareCircleRepository;
import com.carerelay.repository.PersonRepository;
import com.carerelay.util.DatabaseManager;
import com.carerelay.util.DateTimeUtil;
import com.carerelay.util.ValidationException;

import java.util.List;
import java.util.Optional;
import java.util.UUID;

public class PersonService {
    private final DatabaseManager db;
    private final PersonRepository personRepository;
    private final CareCircleRepository careCircleRepository;
    private final AuthorizationService auth;
    private final AuditService auditService;
    private final SessionContext session;
    private final com.carerelay.repository.CarePlanRepository plans;

    public PersonService(
            DatabaseManager db,
            PersonRepository personRepository,
            CareCircleRepository careCircleRepository,
            AuthorizationService auth,
            AuditService auditService,
            SessionContext session, com.carerelay.repository.CarePlanRepository plans
    ) {
        this.db = db;
        this.personRepository = personRepository;
        this.careCircleRepository = careCircleRepository;
        this.auth = auth;
        this.auditService = auditService;
        this.session = session;
        this.plans = plans;
    }

    public List<Person> listAll() {
        return personRepository.findAll().stream().filter(p -> auth.canView(p.id(), RecordType.PERSON_PROFILE)).toList();
    }

    public List<Person> search(String query) {
        return personRepository.search(query).stream().filter(p -> auth.canView(p.id(), RecordType.PERSON_PROFILE)).toList();
    }

    public Optional<Person> findById(String id) {
        auth.require(id, RecordType.PERSON_PROFILE, AuthorizationService.Action.VIEW);
        return personRepository.findById(id);
    }

    public List<CareCircleMember> listCircle(String personId) {
        auth.require(personId, RecordType.PERSON_PROFILE, AuthorizationService.Action.VIEW);
        return careCircleRepository.findByPersonId(personId);
    }

    public Person createPerson(
            String fullName,
            String relationshipTag,
            String preferredContactMethod,
            String preferredLanguage,
            String homeContactWindow,
            String accessibilityNote,
            String primaryClinicRef,
            String nextAppointmentLabel,
            boolean demoData
    ) {
        auth.requireWorkspaceCoordinator();
        String name = DateTimeUtil.requireNonBlank(fullName, "Full name");
        String contact = DateTimeUtil.requireNonBlank(preferredContactMethod, "Preferred contact method");
        String language = DateTimeUtil.requireNonBlank(preferredLanguage, "Preferred language");
        String now = DateTimeUtil.nowIso();
        String id = "PER-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();

        Person person = new Person(
                id,
                name,
                DateTimeUtil.safeTrim(relationshipTag).isEmpty() ? "Care recipient" : relationshipTag.trim(),
                contact,
                language,
                DateTimeUtil.safeTrim(homeContactWindow).isEmpty() ? "Daily, 9:00 AM - 5:00 PM" : homeContactWindow.trim(),
                DateTimeUtil.safeTrim(accessibilityNote),
                DateTimeUtil.safeTrim(primaryClinicRef).isEmpty() ? "Fictional Clinic" : primaryClinicRef.trim(),
                DateTimeUtil.safeTrim(nextAppointmentLabel),
                demoData,
                now,
                now
        );

        db.runInTransaction(conn -> {
            personRepository.insert(person);
            auth.ensureDefaultPermissions(id);
            careCircleRepository.insert(new CareCircleMember(
                    "MBR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                    id,
                    name,
                    Role.PATIENT,
                    "Self / Care recipient",
                    contact,
                    true
            ));
            auditService.record(
                    id,
                    name,
                    session.getActorName(),
                    session.getActiveRole(),
                    "PERSON_CREATED",
                    "Created fictional person profile",
                    RecordType.PERSON_PROFILE.name(),
                    id,
                    "",
                    id,
                    "Added profile for " + name + " (demo record).",
                    "CareRelay (local)",
                    demoData
            );
        });
        return person;
    }

    public Person updateContext(
            String personId,
            String preferredContactMethod,
            String preferredLanguage,
            String homeContactWindow,
            String accessibilityNote,
            String primaryClinicRef,
            String nextAppointmentLabel
    ) {
        auth.require(personId, RecordType.PERSON_PROFILE, AuthorizationService.Action.EDIT);
        Person existing = personRepository.findById(personId)
                .orElseThrow(() -> new ValidationException("Person not found."));
        String contact = DateTimeUtil.requireNonBlank(preferredContactMethod, "Preferred contact method");
        String language = DateTimeUtil.requireNonBlank(preferredLanguage, "Preferred language");
        String now = DateTimeUtil.nowIso();

        Person updated = new Person(
                existing.id(),
                existing.fullName(),
                existing.relationshipTag(),
                contact,
                language,
                DateTimeUtil.safeTrim(homeContactWindow),
                DateTimeUtil.safeTrim(accessibilityNote),
                DateTimeUtil.safeTrim(primaryClinicRef),
                DateTimeUtil.safeTrim(nextAppointmentLabel),
                existing.demoData(),
                existing.createdAt(),
                now
        );

        db.runInTransaction(conn -> {
            personRepository.update(updated);
            auditService.record(
                    personId,
                    existing.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "PERSON_UPDATED",
                    "Updated care coordination context",
                    RecordType.PERSON_PROFILE.name(),
                    personId,
                    existing.preferredContactMethod() + " / " + existing.preferredLanguage(),
                    updated.preferredContactMethod() + " / " + updated.preferredLanguage(),
                    "Updated neutral coordination preferences for " + existing.fullName() + ".",
                    "CareRelay (local)",
                    existing.demoData()
            );
        });
        return updated;
    }

    public CareCircleMember addCircleMember(
            String personId,
            String memberName,
            Role role,
            String relationshipLabel,
            String contactPreference
    ) {
        auth.require(personId, RecordType.PERSON_PROFILE, AuthorizationService.Action.EDIT);
        Person person = personRepository.findById(personId)
                .orElseThrow(() -> new ValidationException("Person not found."));
        String name = DateTimeUtil.requireNonBlank(memberName, "Member name");
        if (role == null) {
            throw new ValidationException("Role is required.");
        }
        String id = "MBR-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        CareCircleMember member = new CareCircleMember(
                id,
                personId,
                name,
                role,
                DateTimeUtil.safeTrim(relationshipLabel).isEmpty() ? role.getDisplayName() : relationshipLabel.trim(),
                DateTimeUtil.safeTrim(contactPreference).isEmpty() ? person.preferredContactMethod() : contactPreference.trim(),
                true
        );

        db.runInTransaction(conn -> {
            careCircleRepository.insert(member);
            plans.findLatestVersion(personId).ifPresent(v -> plans.insertAcknowledgement(
                    new com.carerelay.model.CarePlanAcknowledgement(
                            "ACK-" + UUID.randomUUID(), v.id(), personId, id, name, role, false, "", null)));
            auditService.record(
                    personId,
                    person.fullName(),
                    session.getActorName(),
                    session.getActiveRole(),
                    "CARE_CIRCLE_UPDATED",
                    "Added care-circle member",
                    RecordType.PERSON_PROFILE.name(),
                    id,
                    "",
                    id,
                    "Added " + name + " (" + role.getDisplayName() + ") to " + person.fullName() + "'s care circle.",
                    "CareRelay (local)",
                    person.demoData()
            );
        });
        return member;
    }
}
