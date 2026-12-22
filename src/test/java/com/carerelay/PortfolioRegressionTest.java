package com.carerelay;

import com.carerelay.model.*;
import com.carerelay.service.AuthorizationService;
import com.carerelay.util.PermissionDeniedException;
import com.carerelay.util.ValidationException;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDate;

import static org.junit.jupiter.api.Assertions.*;

class PortfolioRegressionTest {
    @TempDir Path directory;

    private AppContainer app() { return new AppContainer(directory.resolve("regression.db")); }
    private Person person(AppContainer app, boolean demo) {
        return app.personService.createPerson("Fictional Profile", "Demo", "Phone", "English", "", "", "Demo clinic", "", demo);
    }
    private CarePlanVersion plan(AppContainer app, Person person) {
        return app.carePlanService.createNewVersion(person.id(), "Demo plan", "Demo source", "Fictional instructions", "", "", "", "");
    }

    @Test void revokedViewsHideDetailsAggregatesAuditAndStaleExports() throws Exception {
        var app = app(); var p = person(app, true); var v = plan(app, p);
        var h = app.handoffService.createHandoff(p.id(), "Demo item", "Demo clinic", "2026-12-22", "Prior", "Updated", HandoffStatus.RECEIVED);
        var f = app.followUpService.createFollowUp(p.id(), "Demo follow-up", "Clinic", "", "Demo owner", Role.CAREGIVER, LocalDate.now(), "Phone");
        var previousEvents = app.auditService.findAll();
        for (var type : RecordType.values()) app.authorizationService.updateRule(p.id(), Role.PATIENT, type, false, true, true, true);
        app.session.switchRole(Role.PATIENT);
        assertTrue(app.personService.listAll().isEmpty());
        assertTrue(app.personService.search("Fictional").isEmpty());
        assertThrows(PermissionDeniedException.class, () -> app.personService.findById(p.id()));
        assertThrows(PermissionDeniedException.class, () -> app.personService.listCircle(p.id()));
        assertThrows(PermissionDeniedException.class, () -> app.carePlanService.listVersions(p.id()));
        assertThrows(PermissionDeniedException.class, () -> app.carePlanService.getLatestVersion(p.id()));
        assertThrows(PermissionDeniedException.class, () -> app.carePlanService.listAcknowledgements(v.id()));
        assertThrows(PermissionDeniedException.class, () -> app.carePlanService.compareVersions(null, v));
        assertThrows(PermissionDeniedException.class, () -> app.handoffService.listComments(h.id()));
        assertThrows(PermissionDeniedException.class, () -> app.followUpService.listOutreach(f.id()));
        assertThrows(PermissionDeniedException.class, () -> app.authorizationService.getRulesForPerson(p.id()));
        assertTrue(app.handoffService.listAll().isEmpty());
        assertTrue(app.followUpService.listAll().isEmpty());
        assertTrue(app.overviewService.deriveActionItems(20).isEmpty());
        assertEquals(0, app.overviewService.computeMetrics().totalPeople());
        assertTrue(app.overviewService.getRecentActivity(20).isEmpty());
        var export = directory.resolve("filtered.csv");
        app.auditService.exportCsv(export, previousEvents);
        assertFalse(Files.readString(export).contains(p.id()));
        assertThrows(PermissionDeniedException.class, () -> app.carePlanService.createNewVersion(p.id(), "Blocked", "Demo", "Text", "", "", "", ""));
    }

    @Test void categoryVisibilityDoesNotHideOtherPermittedCategories() {
        var app = app(); var p = person(app, true); plan(app, p);
        app.followUpService.createFollowUp(p.id(), "Allowed task", "Demo clinic", "", "Owner", Role.CAREGIVER, LocalDate.now(), "Phone");
        app.authorizationService.updateRule(p.id(), Role.PATIENT, RecordType.CARE_PLAN, false, true, false, false);
        app.session.switchRole(Role.PATIENT);
        assertEquals(1, app.personService.listAll().size());
        assertEquals(1, app.followUpService.listAll().size());
        assertEquals(0, app.overviewService.computeMetrics().pendingAcknowledgements());
        assertTrue(app.auditService.findAll().stream().noneMatch(e -> e.sourceRecordType().equals("CARE_PLAN")));
        assertThrows(PermissionDeniedException.class, () -> app.carePlanService.listVersions(p.id()));
    }

    @Test void resetIsCoordinatorOnlySelectiveAndRetainsAuditHistory() {
        var app = app(); var keep = person(app, false); var remove = person(app, true);
        plan(app, keep); plan(app, remove);
        int auditCount = app.auditRepository.findAll().size();
        for (var role : new Role[]{Role.PATIENT, Role.CAREGIVER, Role.CLINICIAN}) {
            app.session.switchRole(role);
            assertThrows(PermissionDeniedException.class, app.demoDataService::clearAllDemoDataConfirmed);
            assertThrows(PermissionDeniedException.class, app.demoDataService::loadDemoData);
            assertThrows(PermissionDeniedException.class, () -> person(app, true));
        }
        app.session.switchRole(Role.CARE_COORDINATOR);
        app.demoDataService.clearAllDemoDataConfirmed();
        assertTrue(app.personRepository.findById(keep.id()).isPresent());
        assertTrue(app.personRepository.findById(remove.id()).isEmpty());
        assertEquals(1, app.carePlanService.listVersions(keep.id()).size());
        assertTrue(app.carePlanRepository.findVersionsByPersonId(remove.id()).isEmpty());
        assertEquals(auditCount + 1, app.auditRepository.findAll().size());
        assertEquals(auditCount + 1, app.auditService.findAll().size());
        assertTrue(new AppContainer(directory.resolve("regression.db")).personRepository.findById(keep.id()).isPresent());
    }

    @Test void acknowledgementRequiresMatchingRoleOrExplicitCoordinatorDelegation() {
        var app = app(); var p = person(app, true); var v = plan(app, p);
        var member = app.personService.addCircleMember(p.id(), "Fictional clinician", Role.CLINICIAN, "Clinic", "Phone");
        app.session.switchRole(Role.PATIENT);
        assertThrows(PermissionDeniedException.class, () -> app.carePlanService.recordAcknowledgement(v.id(), member.id(), "Wrong actor"));
        app.session.switchRole(Role.CARE_COORDINATOR);
        assertThrows(ValidationException.class, () -> app.carePlanService.recordAcknowledgement(v.id(), member.id(), " "));
        var ack = app.carePlanService.recordAcknowledgement(v.id(), member.id(), "Recorded on behalf: fictional phone confirmation");
        assertTrue(ack.acknowledged());
        assertTrue(app.auditService.query(p.id(), "CARE_PLAN_ACKNOWLEDGED", null, null, null).get(0).summary().contains("recorded acknowledgement for Fictional clinician"));
    }

    @Test void newMembersReceiveCurrentPlanSlotsWithoutChangingOldVersions() {
        var app = app(); var p = person(app, true); var first = plan(app, p); var latest = plan(app, p);
        int before = app.overviewService.computeMetrics().pendingAcknowledgements();
        var member = app.personService.addCircleMember(p.id(), "New caregiver", Role.CAREGIVER, "Family", "Phone");
        assertTrue(app.carePlanService.listAcknowledgements(first.id()).stream().noneMatch(a -> a.memberId().equals(member.id())));
        assertTrue(app.carePlanService.listAcknowledgements(latest.id()).stream().anyMatch(a -> a.memberId().equals(member.id()) && !a.acknowledged()));
        assertEquals(before + 1, app.overviewService.computeMetrics().pendingAcknowledgements());
        app.session.switchRole(Role.CAREGIVER);
        assertTrue(app.carePlanService.recordAcknowledgement(latest.id(), member.id(), "Fictional receipt").acknowledged());
    }

    @Test void urgentActionsAppearBeforeTruncationAndAcknowledgedHandoffsRemainActionable() {
        var app = app();
        for (int i = 0; i < 8; i++) plan(app, person(app, true));
        var p = person(app, true);
        var task = app.followUpService.createFollowUp(p.id(), "Overdue", "Demo clinic", "", "Owner", Role.CAREGIVER, LocalDate.now().minusDays(1), "Phone");
        assertEquals(task.id(), app.overviewService.deriveActionItems(1).get(0).targetRecordId());
        var h = app.handoffService.createHandoff(p.id(), "Demo item", "Demo clinic", "2026-12-22", "Prior", "Updated", HandoffStatus.RECEIVED);
        app.handoffService.acknowledgeReceipt(h.id(), "Fictional receipt");
        assertTrue(app.overviewService.deriveActionItems(50).stream().anyMatch(a -> a.targetRecordId().equals(h.id()) && a.title().contains("awaiting sharing")));
        assertTrue(app.overviewService.deriveActionItems(0).isEmpty());
    }

    @Test void auditDateRangeIncludesFractionalSecondsAndRejectsReversedDates() {
        var app = app(); var p = person(app, true); var date = LocalDate.of(2026, 12, 22);
        app.auditService.recordAt(p.id(), p.fullName(), "Actor", Role.CARE_COORDINATOR, "DATE_TEST", "Test", "PERSON_PROFILE", p.id(), "", "", "Test", "Local", true, "2026-12-22T23:59:59.999");
        assertEquals(1, app.auditService.query(p.id(), "DATE_TEST", date, date, null).size());
        assertThrows(ValidationException.class, () -> app.auditService.query(null, null, date.plusDays(1), date, null));
    }

    @Test void terminalFollowUpsRejectOutreachUntilCancelledTaskIsReopened() {
        var app = app(); var p = person(app, true);
        var task = app.followUpService.createFollowUp(p.id(), "Demo", "Clinic", "", "Owner", Role.CAREGIVER, LocalDate.now(), "Phone");
        app.followUpService.cancel(task.id(), "Fictional cancellation");
        assertThrows(ValidationException.class, () -> app.followUpService.logOutreach(task.id(), "Phone", "Blocked", ""));
        app.followUpService.reopen(task.id(), "Ready again");
        app.followUpService.logOutreach(task.id(), "Phone", "Allowed after reopening", "");
        app.followUpService.confirm(task.id(), "Fictional confirmation");
        app.followUpService.complete(task.id(), "Done");
        assertThrows(ValidationException.class, () -> app.followUpService.logOutreach(task.id(), "Phone", "Blocked", ""));
    }
}
