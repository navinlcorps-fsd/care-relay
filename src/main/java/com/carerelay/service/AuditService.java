package com.carerelay.service;

import com.carerelay.model.AuditEvent;
import com.carerelay.model.Role;
import com.carerelay.repository.AuditRepository;
import com.carerelay.util.CsvExporter;
import com.carerelay.util.DateTimeUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

/**
 * Provides append-only audit recording and strictly read-only audit querying.
 */
public class AuditService {
    private final AuditRepository auditRepository;
    private AuthorizationService auth;

    public void configureAccess(AuthorizationService auth) { this.auth = auth; }

    public boolean canRead(AuditEvent event) {
        if (auth == null) return false;
        if (event.personId() == null || event.personId().isBlank()) return auth.isWorkspaceCoordinator();
        if (auth.canReadArchivedHistory(event.personId())) return true;
        try { return auth.canView(event.personId(), com.carerelay.model.RecordType.valueOf(event.sourceRecordType())); }
        catch (IllegalArgumentException ex) { return auth.canView(event.personId(), com.carerelay.model.RecordType.PERSON_PROFILE); }
    }

    public AuditService(AuditRepository auditRepository) {
        this.auditRepository = auditRepository;
    }

    public AuditEvent record(
            String personId,
            String personName,
            String actorName,
            Role actorRole,
            String eventType,
            String action,
            String sourceRecordType,
            String sourceRecordId,
            String beforeRef,
            String afterRef,
            String summary,
            String sourceSystem,
            boolean demoData
    ) {
        return recordAt(
                personId, personName, actorName, actorRole, eventType, action,
                sourceRecordType, sourceRecordId, beforeRef, afterRef, summary,
                sourceSystem, demoData, DateTimeUtil.nowIso()
        );
    }

    public AuditEvent recordAt(
            String personId,
            String personName,
            String actorName,
            Role actorRole,
            String eventType,
            String action,
            String sourceRecordType,
            String sourceRecordId,
            String beforeRef,
            String afterRef,
            String summary,
            String sourceSystem,
            boolean demoData,
            String createdAtIso
    ) {
        String id = "AUD-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase();
        AuditEvent event = new AuditEvent(
                id,
                personId,
                personName == null ? "Workspace" : personName,
                actorName == null ? "System" : actorName,
                actorRole == null ? Role.CARE_COORDINATOR : actorRole,
                eventType,
                action,
                sourceRecordType,
                sourceRecordId == null ? "" : sourceRecordId,
                beforeRef == null ? "" : beforeRef,
                afterRef == null ? "" : afterRef,
                summary == null ? "" : summary,
                sourceSystem == null ? "CareRelay (local)" : sourceSystem,
                demoData,
                createdAtIso
        );
        auditRepository.append(event);
        return event;
    }

    public List<AuditEvent> findAll() {
        return auditRepository.findAll().stream().filter(this::canRead).toList();
    }

    public List<AuditEvent> query(String personId, String eventType, LocalDate fromDate, LocalDate toDate, String searchText) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate))
            throw new com.carerelay.util.ValidationException("From date must not be after To date.");
        return auditRepository.query(personId, eventType, fromDate, toDate, searchText).stream().filter(this::canRead).toList();
    }

    public void exportCsv(Path targetFile, List<AuditEvent> events) throws IOException {
        CsvExporter.writeAuditCsv(targetFile, events.stream().filter(this::canRead).toList());
    }

    public void updateEvent(String id, String summary) {
        throw new UnsupportedOperationException("Audit events are strictly read-only and immutable.");
    }

    public void deleteEvent(String id) {
        throw new UnsupportedOperationException("Audit events are strictly read-only and immutable.");
    }
}
