package com.carerelay;

import com.carerelay.model.AuditEvent;
import com.carerelay.model.CareCircleMember;
import com.carerelay.model.CarePlanAcknowledgement;
import com.carerelay.model.CarePlanVersion;
import com.carerelay.model.FollowUpStatus;
import com.carerelay.model.FollowUpTask;
import com.carerelay.model.HandoffStatus;
import com.carerelay.model.MedicationHandoff;
import com.carerelay.model.OverviewMetrics;
import com.carerelay.model.Person;
import com.carerelay.model.RecordType;
import com.carerelay.model.Role;
import com.carerelay.util.CsvExporter;
import com.carerelay.util.PermissionDeniedException;
import com.carerelay.util.TextDiffUtil;
import com.carerelay.util.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

class CareRelayCoreTest {

    @TempDir
    Path tempDir;

    private AppContainer newContainer(String fileName) {
        return new AppContainer(tempDir.resolve(fileName));
    }

    @Test
    void emptyDatabaseProducesZeroMetricsAndSafeEmptyStates() {
        AppContainer app = newContainer("empty.db");
        assertFalse(app.demoDataService.hasDemoData());
        OverviewMetrics m = app.overviewService.computeMetrics();
        assertEquals(0, m.totalPeople());
        assertEquals(0, m.followUpsNeedingAction());
        assertEquals(0, m.pendingAcknowledgements());
        assertEquals(0, m.upcomingAppointments());
        assertTrue(app.overviewService.deriveActionItems(5).isEmpty());
        assertTrue(app.auditService.findAll().isEmpty());
    }

    @Test
    void carePlanVersioningPreservesHistoryAndComputesDiffAndAcknowledgements() {
        AppContainer app = newContainer("plans.db");
        Person p = app.personService.createPerson("Alex Demo", "Care recipient", "Phone", "English",
                "9-5", "", "Demo Clinic", "", true);
        CareCircleMember caregiver = app.personService.addCircleMember(p.id(), "Sam Demo", Role.CAREGIVER, "Family", "Phone");

        CarePlanVersion v1 = app.carePlanService.createNewVersion(
                p.id(), "Initial Sheet", "Demo Clinic",
                "Morning check-in only", "Visit in 2 weeks", "Desk: 555-0100", "Demo note", "Initial"
        );
        CarePlanVersion v2 = app.carePlanService.createNewVersion(
                p.id(), "Updated Sheet", "Demo Clinic",
                "Morning and evening check-in", "Visit in 2 weeks", "Desk: 555-0100", "Demo note", "Added evening"
        );

        assertEquals(1, v1.versionNumber());
        assertEquals(2, v2.versionNumber());
        List<CarePlanVersion> all = app.carePlanService.listVersions(p.id());
        assertEquals(2, all.size());
        assertEquals("Morning check-in only", all.get(1).dailySupportSection());

        List<TextDiffUtil.SectionDiff> diffs = app.carePlanService.compareVersions(v1, v2);
        assertTrue(diffs.get(0).changed());
        assertFalse(diffs.get(1).changed());

        List<CarePlanAcknowledgement> acks = app.carePlanService.listAcknowledgements(v2.id());
        assertEquals(2, acks.size());
        assertTrue(acks.stream().noneMatch(CarePlanAcknowledgement::acknowledged));

        CarePlanAcknowledgement done = app.carePlanService.recordAcknowledgement(v2.id(), caregiver.id(), "Reviewed");
        assertTrue(done.acknowledged());
        assertNotNull(done.acknowledgedAt());

        assertThrows(ValidationException.class,
                () -> app.carePlanService.recordAcknowledgement(v2.id(), caregiver.id(), "Again"));
    }

    @Test
    void handoffTransitionsEnforceValidWorkflowAndPreserveVerbatimInstructions() {
        AppContainer app = newContainer("handoffs.db");
        Person p = app.personService.createPerson("Taylor Demo", "Care recipient", "SMS", "English",
                "10-6", "", "Valley Demo", "", true);

        MedicationHandoff h = app.handoffService.createHandoff(
                p.id(), "Demo Item X", "Dr. Demo", LocalDate.now().toString(),
                "1 fictional unit morning", "1 fictional unit evening", HandoffStatus.NEEDS_REVIEW
        );

        // Cannot jump straight to Shared With Home before Acknowledgement
        assertThrows(ValidationException.class,
                () -> app.handoffService.markSharedWithHome(h.id(), "Too early"));

        // Clarification requires non-blank note
        assertThrows(ValidationException.class,
                () -> app.handoffService.requestClarification(h.id(), "   "));

        MedicationHandoff clar = app.handoffService.requestClarification(h.id(), "Please confirm timing wording.");
        assertEquals(HandoffStatus.CLARIFICATION_REQUESTED, clar.status());
        assertEquals("1 fictional unit morning", clar.priorInstruction());
        assertEquals("1 fictional unit evening", clar.updatedInstruction());

        MedicationHandoff ack = app.handoffService.acknowledgeReceipt(h.id(), "Confirmed with clinic.");
        assertEquals(HandoffStatus.ACKNOWLEDGED, ack.status());
        assertNotNull(ack.acknowledgedBy());

        MedicationHandoff shared = app.handoffService.markSharedWithHome(h.id(), "Printed sheet delivered.");
        assertEquals(HandoffStatus.SHARED_WITH_HOME, shared.status());
        assertNotNull(shared.sharedWithHomeBy());

        // Terminal status cannot transition back
        assertThrows(ValidationException.class,
                () -> app.handoffService.markNeedsReview(h.id(), "Reopen"));
    }

    @Test
    void followUpTransitionsOwnershipAndOverdueCalculationWork() {
        AppContainer app = newContainer("followups.db");
        Person p = app.personService.createPerson("Morgan Demo", "Care recipient", "Phone", "English",
                "8-4", "", "Metro Demo", "", true);

        FollowUpTask overdueTask = app.followUpService.createFollowUp(
                p.id(), "Confirm ride", "Metro Demo", "Call driver", "Jordan", Role.CARE_COORDINATOR,
                LocalDate.now().minusDays(2), "Phone call"
        );
        assertTrue(overdueTask.isOverdue(LocalDate.now()));
        assertEquals(FollowUpStatus.NEEDS_SCHEDULING, overdueTask.status());

        FollowUpTask inProgress = app.followUpService.logOutreach(overdueTask.id(), "Phone call", "Left voicemail", "Waiting");
        assertEquals(FollowUpStatus.CONTACT_IN_PROGRESS, inProgress.status());

        FollowUpTask reassigned = app.followUpService.reassignOwner(overdueTask.id(), "Sam Caregiver", Role.CAREGIVER);
        assertEquals("Sam Caregiver", reassigned.ownerName());

        // Cannot complete before confirming
        assertThrows(ValidationException.class,
                () -> app.followUpService.complete(overdueTask.id(), "Skipping confirm"));

        FollowUpTask confirmed = app.followUpService.confirm(overdueTask.id(), "Confirmed Friday 10 AM (demo)");
        assertEquals(FollowUpStatus.CONFIRMED, confirmed.status());

        FollowUpTask completed = app.followUpService.complete(overdueTask.id(), "Done");
        assertEquals(FollowUpStatus.COMPLETED, completed.status());
        assertFalse(completed.isOverdue(LocalDate.now()));
    }

    @Test
    void roleBasedPermissionsAreEnforcedInServiceLayerAndAudited() {
        AppContainer app = newContainer("perms.db");
        Person p = app.personService.createPerson("Jamie Demo", "Care recipient", "Email", "English",
                "9-5", "", "Demo Clinic", "", true);

        app.session.switchRole(Role.PATIENT);
        assertThrows(PermissionDeniedException.class, () -> app.carePlanService.createNewVersion(
                p.id(), "Blocked", "Clinic", "Text", "", "", "", ""
        ));
        assertThrows(PermissionDeniedException.class, () -> app.followUpService.createFollowUp(
                p.id(), "Blocked", "Clinic", "", "Owner", Role.PATIENT, LocalDate.now(), "Email"
        ));
        assertThrows(PermissionDeniedException.class, () -> app.authorizationService.updateRule(
                p.id(), Role.PATIENT, RecordType.CARE_PLAN, true, true, true, false
        ));

        app.session.switchRole(Role.CARE_COORDINATOR);
        app.authorizationService.updateRule(p.id(), Role.CAREGIVER, RecordType.CARE_PLAN, true, true, true, false);
        assertTrue(app.authorizationService.can(p.id(), Role.CAREGIVER, RecordType.CARE_PLAN, com.carerelay.service.AuthorizationService.Action.EDIT));

        List<AuditEvent> permEvents = app.auditService.query(p.id(), "PERMISSION_CHANGED", null, null, null);
        assertEquals(1, permEvents.size());
    }

    @Test
    void auditTrailIsImmutableAndPersistsAcrossReopen() {
        String dbName = "persist.db";
        AppContainer firstRun = newContainer(dbName);
        firstRun.demoDataService.loadDemoData();
        int peopleCount = firstRun.personService.listAll().size();
        int auditCount = firstRun.auditService.findAll().size();
        assertTrue(peopleCount > 0);
        assertTrue(auditCount > 0);

        assertThrows(UnsupportedOperationException.class, () -> firstRun.auditService.updateEvent("AUD-1", "tampered"));
        assertThrows(UnsupportedOperationException.class, () -> firstRun.auditService.deleteEvent("AUD-1"));

        // Reopen fresh container pointing at same SQLite file
        AppContainer reopened = newContainer(dbName);
        assertEquals(peopleCount, reopened.personService.listAll().size());
        assertEquals(auditCount, reopened.auditService.findAll().size());
    }

    @Test
    void csvExportMarksFictionalDataAndEscapesSpecialCharactersAndFormulas() throws Exception {
        AppContainer app = newContainer("csv.db");
        Person csvPerson = app.personService.createPerson("CSV Demo", "Demo", "Phone", "English", "", "", "", "", true);
        app.auditService.record(
                csvPerson.id(), "Evelyn, \"Demo\"", "Jordan", Role.CARE_COORDINATOR,
                "CARE_PLAN_VERSION_CREATED", "Shared plan", "CARE_PLAN", "CP-1",
                "v1", "v2", "=SUM(A1:A2) potential formula", "Demo Clinic", true
        );
        List<AuditEvent> events = app.auditService.query(csvPerson.id(), "CARE_PLAN_VERSION_CREATED", null, null, null);
        assertEquals(1, events.size());

        Path out = tempDir.resolve("export.csv");
        app.auditService.exportCsv(out, events);
        String content = Files.readString(out);

        assertTrue(content.contains("DEMO DATA / FICTIONAL RECORDS ONLY"));
        assertTrue(content.contains("\"Evelyn, \"\"Demo\"\"\""));
        assertTrue(content.contains("'=SUM(A1:A2)"));
        assertEquals("'=cmd", CsvExporter.escape("=cmd"));
    }

    @Test
    void inputValidationRejectsBlankRequiredFields() {
        AppContainer app = newContainer("validation.db");
        assertThrows(ValidationException.class, () -> app.personService.createPerson(
                "  ", "Tag", "Phone", "English", "9-5", "", "Clinic", "", true
        ));
        Person p = app.personService.createPerson("Valid Name", "Tag", "Phone", "English", "9-5", "", "Clinic", "", true);
        assertThrows(ValidationException.class, () -> app.carePlanService.createNewVersion(
                p.id(), "", "Clinic", "Daily", "", "", "", ""
        ));
        assertThrows(ValidationException.class, () -> app.handoffService.createHandoff(
                p.id(), "Label", "Source", "", "Prior", "Updated", HandoffStatus.RECEIVED
        ));
    }

    @Test
    void overviewGroupsPendingCarePlanAcknowledgementsPerPersonWithoutDuplicateCards() {
        AppContainer app = newContainer("overview-group.db");
        app.demoDataService.loadDemoData();

        List<com.carerelay.model.ActionItem> items = app.overviewService.deriveActionItems(10);
        long evelynAckCards = items.stream()
                .filter(i -> "Care Plan".equals(i.category()) && "PER-DEMO-01".equals(i.personId()))
                .count();
        assertEquals(1, evelynAckCards, "Pending acknowledgements for the same person should be grouped into one card.");

        List<com.carerelay.model.ActionItem> topThree = app.overviewService.deriveActionItems(3);
        assertEquals(3, topThree.size());
        assertEquals("HIGH", topThree.get(0).urgency());
        assertTrue(topThree.stream().anyMatch(i -> "Medication Handoff".equals(i.category())));
    }

    @Test
    void followUpCancelAndReopenEnforceTransitionsAndAudit() {
        AppContainer app = newContainer("followup-cancel.db");
        Person p = app.personService.createPerson("Casey Demo", "Care recipient", "Phone", "English",
                "9-5", "", "Demo Clinic", "", true);
        FollowUpTask task = app.followUpService.createFollowUp(
                p.id(), "Schedule check-in", "Demo Clinic", "Request", "Jordan",
                Role.CARE_COORDINATOR, LocalDate.now().plusDays(1), "Phone call"
        );
        FollowUpTask cancelled = app.followUpService.cancel(task.id(), "Rescheduling later");
        assertEquals(FollowUpStatus.CANCELLED, cancelled.status());
        assertFalse(cancelled.isOverdue(LocalDate.now().plusDays(10)));

        FollowUpTask reopened = app.followUpService.reopen(task.id(), "Ready to schedule again");
        assertEquals(FollowUpStatus.NEEDS_SCHEDULING, reopened.status());

        List<AuditEvent> events = app.auditService.query(p.id(), "FOLLOW_UP_STATUS_CHANGED", null, null, null);
        assertEquals(2, events.size());
    }
}
