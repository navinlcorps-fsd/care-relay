package com.carerelay.service;

import com.carerelay.model.CareCircleMember;
import com.carerelay.model.CarePlanAcknowledgement;
import com.carerelay.model.CarePlanVersion;
import com.carerelay.model.FollowUpOutreach;
import com.carerelay.model.FollowUpStatus;
import com.carerelay.model.FollowUpTask;
import com.carerelay.model.HandoffComment;
import com.carerelay.model.HandoffStatus;
import com.carerelay.model.MedicationHandoff;
import com.carerelay.model.Person;
import com.carerelay.model.Role;
import com.carerelay.repository.AppMetaRepository;
import com.carerelay.repository.CareCircleRepository;
import com.carerelay.repository.CarePlanRepository;
import com.carerelay.repository.FollowUpRepository;
import com.carerelay.repository.MedicationHandoffRepository;
import com.carerelay.repository.PersonRepository;
import com.carerelay.util.DatabaseManager;
import com.carerelay.util.DateTimeUtil;

import java.sql.Statement;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.UUID;

/**
 * Opt-in loader for entirely fictional demonstration records.
 * No clinical facts, real patients, real clinics, or real medications are included.
 */
public class DemoDataService {
    private static final String META_DEMO_LOADED = "demo_data_loaded";

    private final DatabaseManager db;
    private final PersonRepository personRepository;
    private final CareCircleRepository careCircleRepository;
    private final CarePlanRepository carePlanRepository;
    private final MedicationHandoffRepository handoffRepository;
    private final FollowUpRepository followUpRepository;
    private final AuthorizationService auth;
    private final AuditService auditService;
    private final AppMetaRepository metaRepository;

    public DemoDataService(
            DatabaseManager db,
            PersonRepository personRepository,
            CareCircleRepository careCircleRepository,
            CarePlanRepository carePlanRepository,
            MedicationHandoffRepository handoffRepository,
            FollowUpRepository followUpRepository,
            AuthorizationService auth,
            AuditService auditService,
            AppMetaRepository metaRepository
    ) {
        this.db = db;
        this.personRepository = personRepository;
        this.careCircleRepository = careCircleRepository;
        this.carePlanRepository = carePlanRepository;
        this.handoffRepository = handoffRepository;
        this.followUpRepository = followUpRepository;
        this.auth = auth;
        this.auditService = auditService;
        this.metaRepository = metaRepository;
    }

    public boolean hasDemoData() {
        return personRepository.count() > 0;
    }

    public void loadDemoData() {
        auth.requireWorkspaceCoordinator();
        if (personRepository.count() > 0) {
            return;
        }
        LocalDate today = DateTimeUtil.today();
        LocalDateTime now = LocalDateTime.now();

        db.runInTransaction(conn -> {
            // 1. Fictional people
            Person evelyn = createPerson("PER-DEMO-01", "Evelyn Carter", "Care recipient · Demo", "Phone call", "English",
                    "Daily, 8:00 AM - 6:00 PM", "Uses mobility aid for longer walks; prefers written visit summaries.",
                    "Riverside Demo Clinic", DateTimeUtil.formatDisplayDate(today.plusDays(4)),
                    DateTimeUtil.formatIso(now.minusDays(14)));

            Person lena = createPerson("PER-DEMO-02", "Lena Morales", "Care recipient · Demo", "SMS / Text", "English & Spanish",
                    "Weekdays, 10:00 AM - 7:00 PM", "Prefers large-print printed handoff sheets.",
                    "Valley Demo Health", DateTimeUtil.formatDisplayDate(today.plusDays(6)),
                    DateTimeUtil.formatIso(now.minusDays(12)));

            Person marcus = createPerson("PER-DEMO-03", "Marcus Reed", "Care recipient · Demo", "Phone call", "English",
                    "Daily, 9:00 AM - 4:00 PM", "Needs ride coordination for morning clinic visits.",
                    "Lakeside Demo Group", DateTimeUtil.formatDisplayDate(today.plusDays(2)),
                    DateTimeUtil.formatIso(now.minusDays(10)));

            Person thomas = createPerson("PER-DEMO-04", "Thomas Blake", "Care recipient · Demo", "Email", "English",
                    "Weekdays, 8:30 AM - 5:00 PM", "Copies family caregiver on all scheduling confirmations.",
                    "Metro Demo Care", DateTimeUtil.formatDisplayDate(today.plusDays(9)),
                    DateTimeUtil.formatIso(now.minusDays(8)));

            // 2. Care circle members & default permissions
            CareCircleMember evelynSelf = addMember("MBR-E1", evelyn.id(), "Evelyn Carter", Role.PATIENT, "Self", "Phone call");
            CareCircleMember maya = addMember("MBR-E2", evelyn.id(), "Maya Carter", Role.CAREGIVER, "Family caregiver", "Phone call");
            CareCircleMember drPark = addMember("MBR-E3", evelyn.id(), "Dr. Park (Demo)", Role.CLINICIAN, "Fictional clinician", "Clinic portal (demo)");
            CareCircleMember jordan = addMember("MBR-E4", evelyn.id(), "Jordan Patel", Role.CARE_COORDINATOR, "Care coordinator", "Phone call");

            CareCircleMember lenaSelf = addMember("MBR-L1", lena.id(), "Lena Morales", Role.PATIENT, "Self", "SMS / Text");
            CareCircleMember sofia = addMember("MBR-L2", lena.id(), "Sofia Morales", Role.CAREGIVER, "Family caregiver", "SMS / Text");
            addMember("MBR-L3", lena.id(), "Dr. Alvarez (Demo)", Role.CLINICIAN, "Fictional clinician", "Clinic desk (demo)");

            addMember("MBR-M1", marcus.id(), "Marcus Reed", Role.PATIENT, "Self", "Phone call");
            CareCircleMember drew = addMember("MBR-M2", marcus.id(), "Drew Reed", Role.CAREGIVER, "Care partner", "Phone call");
            addMember("MBR-M3", marcus.id(), "Jordan Patel", Role.CARE_COORDINATOR, "Care coordinator", "Phone call");

            addMember("MBR-T1", thomas.id(), "Thomas Blake", Role.PATIENT, "Self", "Email");
            addMember("MBR-T2", thomas.id(), "Ruth Blake", Role.CAREGIVER, "Family caregiver", "Email");

            for (Person p : List.of(evelyn, lena, marcus, thomas)) {
                auth.ensureDefaultPermissions(p.id());
            }

            // 3. Versioned Care Plans (Evelyn has v1 & v2 so diff is immediately visible)
            CarePlanVersion ev1 = new CarePlanVersion(
                    "CP-DEMO-101", evelyn.id(), 1,
                    "Post-visit home coordination sheet",
                    "Riverside Demo Clinic (fictional)",
                    "Dr. Park (Demo)", Role.CLINICIAN,
                    "- Share written visit summary with Maya Carter.\n- Keep morning check-in sheet near the kitchen table.\n- Call clinic office during business hours for non-urgent questions.",
                    "- General check-in recommended in 2 weeks (fictional).\n- Confirm ride with family caregiver 2 days prior.",
                    "- Fictional Clinic Desk: (555) 010-1000\n- Care Coordinator (Jordan Patel): (555) 010-1044\n- Family Caregiver (Maya Carter): (555) 010-1099",
                    "Demo placeholder note — fictional instructions only, not clinical advice.",
                    "Initial post-visit instructions recorded from demo clinic.",
                    true,
                    DateTimeUtil.formatIso(now.minusDays(7))
            );
            carePlanRepository.insertVersion(ev1);
            for (CareCircleMember m : List.of(evelynSelf, maya, drPark, jordan)) {
                carePlanRepository.insertAcknowledgement(new CarePlanAcknowledgement(
                        "ACK-" + UUID.randomUUID().toString().substring(0, 8).toUpperCase(),
                        ev1.id(), evelyn.id(), m.id(), m.memberName(), m.role(),
                        true, "Reviewed v1 demo sheet.", DateTimeUtil.formatIso(now.minusDays(6))
                ));
            }

            CarePlanVersion ev2 = new CarePlanVersion(
                    "CP-DEMO-102", evelyn.id(), 2,
                    "Updated home coordination sheet",
                    "Riverside Demo Clinic (fictional)",
                    "Dr. Park (Demo)", Role.CLINICIAN,
                    "- Share written visit summary with Maya Carter.\n- Keep updated morning and evening check-in sheet on the kitchen counter.\n- Confirm caregiver availability for the afternoon check-in window.\n- Call clinic office during business hours for non-urgent questions.",
                    "- Follow-up check-in recommended on " + DateTimeUtil.formatDisplayDate(today.plusDays(4)) + " (fictional).\n- Confirm ride with Maya Carter 48 hours ahead.",
                    "- Fictional Clinic Desk: (555) 010-1000\n- Care Coordinator (Jordan Patel): (555) 010-1044\n- Family Caregiver (Maya Carter): (555) 010-1099",
                    "Demo update — fictional instructions for demonstration only. Confirm any unclear items with the clinician.",
                    "Added afternoon check-in window and updated follow-up target date.",
                    true,
                    DateTimeUtil.formatIso(now.minusHours(5))
            );
            carePlanRepository.insertVersion(ev2);
            carePlanRepository.insertAcknowledgement(new CarePlanAcknowledgement(
                    "ACK-DEMO-E1", ev2.id(), evelyn.id(), evelynSelf.id(), evelynSelf.memberName(), evelynSelf.role(),
                    false, "", null
            ));
            carePlanRepository.insertAcknowledgement(new CarePlanAcknowledgement(
                    "ACK-DEMO-E2", ev2.id(), evelyn.id(), maya.id(), maya.memberName(), maya.role(),
                    false, "", null
            ));
            carePlanRepository.insertAcknowledgement(new CarePlanAcknowledgement(
                    "ACK-DEMO-E3", ev2.id(), evelyn.id(), drPark.id(), drPark.memberName(), drPark.role(),
                    true, "Supplied updated fictional sheet.", DateTimeUtil.formatIso(now.minusHours(5))
            ));
            carePlanRepository.insertAcknowledgement(new CarePlanAcknowledgement(
                    "ACK-DEMO-E4", ev2.id(), evelyn.id(), jordan.id(), jordan.memberName(), jordan.role(),
                    true, "Ready to share with family circle.", DateTimeUtil.formatIso(now.minusHours(3))
            ));

            CarePlanVersion lv1 = new CarePlanVersion(
                    "CP-DEMO-201", lena.id(), 1,
                    "Bilingual home coordination summary",
                    "Valley Demo Health (fictional)",
                    "Dr. Alvarez (Demo)", Role.CLINICIAN,
                    "- Provide printed coordination sheet in English & Spanish.\n- Review updated handoff notes with Sofia Morales.",
                    "- Check-in requested within 10 days (fictional).",
                    "- Valley Demo Desk: (555) 010-2200\n- Family Caregiver (Sofia Morales): (555) 010-2299",
                    "Demo placeholder — fictional instructions only.",
                    "Initial bilingual summary entered.",
                    true,
                    DateTimeUtil.formatIso(now.minusDays(3))
            );
            carePlanRepository.insertVersion(lv1);
            carePlanRepository.insertAcknowledgement(new CarePlanAcknowledgement(
                    "ACK-DEMO-L1", lv1.id(), lena.id(), lenaSelf.id(), lenaSelf.memberName(), lenaSelf.role(),
                    true, "Received copy.", DateTimeUtil.formatIso(now.minusDays(2))
            ));
            carePlanRepository.insertAcknowledgement(new CarePlanAcknowledgement(
                    "ACK-DEMO-L2", lv1.id(), lena.id(), sofia.id(), sofia.memberName(), sofia.role(),
                    false, "", null
            ));

            // 4. Medication Handoffs (strictly fictional labels & text)
            MedicationHandoff h1 = new MedicationHandoff(
                    "HOF-DEMO-01", lena.id(),
                    "Demo Item A (Fictional)",
                    "Dr. Alvarez / Valley Demo Health",
                    DateTimeUtil.formatIso(now.minusHours(4)),
                    today.toString(),
                    "1 fictional unit in the morning (demo text only)",
                    "1 fictional unit in the evening (demo text only)",
                    HandoffStatus.NEEDS_REVIEW,
                    "", null, null, null, null, true,
                    DateTimeUtil.formatIso(now.minusHours(4))
            );
            handoffRepository.insert(h1);
            handoffRepository.insertComment(new HandoffComment(
                    "HCM-DEMO-01", h1.id(), "Dr. Alvarez (Demo)", Role.CLINICIAN,
                    "Fictional note from today's demo visit. Text transcribed verbatim for coordination review.",
                    DateTimeUtil.formatIso(now.minusHours(4))
            ));

            MedicationHandoff h2 = new MedicationHandoff(
                    "HOF-DEMO-02", evelyn.id(),
                    "Demo Item B (Fictional)",
                    "Dr. Park / Riverside Demo Clinic",
                    DateTimeUtil.formatIso(now.minusDays(1)),
                    today.plusDays(1).toString(),
                    "Fictional schedule placeholder: Monday / Wednesday",
                    "Fictional schedule placeholder: Tuesday / Thursday",
                    HandoffStatus.CLARIFICATION_REQUESTED,
                    "Can the clinic confirm whether this replaces the prior printed sheet?",
                    null, null, null, null, true,
                    DateTimeUtil.formatIso(now.minusHours(12))
            );
            handoffRepository.insert(h2);
            handoffRepository.insertComment(new HandoffComment(
                    "HCM-DEMO-02", h2.id(), "Maya Carter", Role.CAREGIVER,
                    "Can the clinic confirm whether this replaces the prior printed sheet?",
                    DateTimeUtil.formatIso(now.minusHours(12))
            ));

            MedicationHandoff h3 = new MedicationHandoff(
                    "HOF-DEMO-03", marcus.id(),
                    "Demo Item C (Fictional)",
                    "Lakeside Demo Group",
                    DateTimeUtil.formatIso(now.minusDays(4)),
                    today.minusDays(3).toString(),
                    "Prior fictional instruction sheet v1",
                    "Updated fictional instruction sheet v2",
                    HandoffStatus.SHARED_WITH_HOME,
                    "", "Drew Reed", DateTimeUtil.formatIso(now.minusDays(3)),
                    "Jordan Patel", DateTimeUtil.formatIso(now.minusDays(3).plusHours(2)),
                    true, DateTimeUtil.formatIso(now.minusDays(3).plusHours(2))
            );
            handoffRepository.insert(h3);

            // 5. Follow-up Coordination Tasks
            FollowUpTask f1 = new FollowUpTask(
                    "FUP-DEMO-01", evelyn.id(),
                    "Schedule recommended follow-up visit",
                    "Riverside Demo Clinic",
                    "Fictional clinic request: coordinate a follow-up visit time that works with Maya's schedule.",
                    "Jordan Patel", Role.CARE_COORDINATOR,
                    today.plusDays(2), "Phone call",
                    FollowUpStatus.CONTACT_IN_PROGRESS, "",
                    "Left voicemail with clinic scheduling desk; awaiting callback.",
                    true, DateTimeUtil.formatIso(now.minusDays(2)), DateTimeUtil.formatIso(now.minusHours(3))
            );
            followUpRepository.insert(f1);
            followUpRepository.insertOutreach(new FollowUpOutreach(
                    "OUT-DEMO-01", f1.id(), "Jordan Patel", Role.CARE_COORDINATOR, "Phone call",
                    "Called clinic desk to ask for afternoon options.", "Voicemail left; waiting for return call.",
                    DateTimeUtil.formatIso(now.minusDays(1))
            ));
            followUpRepository.insertOutreach(new FollowUpOutreach(
                    "OUT-DEMO-02", f1.id(), "Jordan Patel", Role.CARE_COORDINATOR, "Phone call",
                    "Checked in with Maya Carter about preferred days.", "Tuesday or Wednesday afternoon works best.",
                    DateTimeUtil.formatIso(now.minusHours(3))
            ));

            FollowUpTask f2 = new FollowUpTask(
                    "FUP-DEMO-02", marcus.id(),
                    "Confirm transportation for demo visit",
                    "Lakeside Demo Group",
                    "Fictional follow-up request: confirm ride details prior to the morning visit.",
                    "Drew Reed", Role.CAREGIVER,
                    today.minusDays(1), "Phone call",
                    FollowUpStatus.NEEDS_SCHEDULING, "", "",
                    true, DateTimeUtil.formatIso(now.minusDays(4)), DateTimeUtil.formatIso(now.minusDays(4))
            );
            followUpRepository.insert(f2);

            FollowUpTask f3 = new FollowUpTask(
                    "FUP-DEMO-03", lena.id(),
                    "Confirm bilingual check-in time",
                    "Valley Demo Health",
                    "Fictional follow-up request: verify preferred time window with Sofia Morales.",
                    "Sofia Morales", Role.CAREGIVER,
                    today.plusDays(5), "SMS / Text",
                    FollowUpStatus.CONFIRMED, "Demo slot confirmed for 2:30 PM (fictional).",
                    "Confirmed via demo coordination log.",
                    true, DateTimeUtil.formatIso(now.minusDays(3)), DateTimeUtil.formatIso(now.minusDays(1))
            );
            followUpRepository.insert(f3);

            FollowUpTask f4 = new FollowUpTask(
                    "FUP-DEMO-04", thomas.id(),
                    "Share printed summary after visit",
                    "Metro Demo Care",
                    "Fictional request: deliver printed copy of visit summary to Ruth Blake.",
                    "Jordan Patel", Role.CARE_COORDINATOR,
                    today.minusDays(2), "Email",
                    FollowUpStatus.COMPLETED, "Confirmed receipt with Ruth Blake.",
                    "Marked completed after family confirmation.",
                    true, DateTimeUtil.formatIso(now.minusDays(6)), DateTimeUtil.formatIso(now.minusDays(2))
            );
            followUpRepository.insert(f4);

            // 6. Seed realistic chronological audit events
            auditService.recordAt(evelyn.id(), evelyn.fullName(), "Dr. Park (Demo)", Role.CLINICIAN,
                    "CARE_PLAN_VERSION_CREATED", "Shared updated care plan (v2)", "CARE_PLAN", ev2.id(),
                    "v1 (CP-DEMO-101)", "v2 (CP-DEMO-102)",
                    "Updated home coordination sheet received from Riverside Demo Clinic.",
                    "Riverside Demo Clinic (fictional)", true, DateTimeUtil.formatIso(now.minusHours(5)));

            auditService.recordAt(lena.id(), lena.fullName(), "Dr. Alvarez (Demo)", Role.CLINICIAN,
                    "HANDOFF_CREATED", "Medication handoff recorded", "MEDICATION_HANDOFF", h1.id(),
                    "", "Needs Review",
                    "Recorded fictional handoff 'Demo Item A (Fictional)' with verbatim instructions.",
                    "Valley Demo Health (fictional)", true, DateTimeUtil.formatIso(now.minusHours(4)));

            auditService.recordAt(evelyn.id(), evelyn.fullName(), "Jordan Patel", Role.CARE_COORDINATOR,
                    "CARE_PLAN_ACKNOWLEDGED", "Care plan acknowledged (v2)", "CARE_PLAN", ev2.id(),
                    "Pending", "Acknowledged",
                    "Jordan Patel acknowledged care plan v2 and marked it ready for family review.",
                    "CareRelay (local)", true, DateTimeUtil.formatIso(now.minusHours(3)));

            auditService.recordAt(evelyn.id(), evelyn.fullName(), "Jordan Patel", Role.CARE_COORDINATOR,
                    "FOLLOW_UP_OUTREACH_LOGGED", "Outreach logged (Phone call)", "FOLLOW_UP", f1.id(),
                    "Needs Scheduling", "Contact in Progress",
                    "Checked in with Maya Carter about preferred days for recommended follow-up.",
                    "CareRelay (local)", true, DateTimeUtil.formatIso(now.minusHours(2)));

            auditService.recordAt(evelyn.id(), evelyn.fullName(), "Maya Carter", Role.CAREGIVER,
                    "HANDOFF_STATUS_CHANGED", "Clarification requested (Demo Item B)", "MEDICATION_HANDOFF", h2.id(),
                    "Needs Review", "Clarification Requested",
                    "Requested confirmation on whether fictional Demo Item B replaces the prior sheet.",
                    "CareRelay (local)", true, DateTimeUtil.formatIso(now.minusDays(1)));

            auditService.recordAt(thomas.id(), thomas.fullName(), "Jordan Patel", Role.CARE_COORDINATOR,
                    "FOLLOW_UP_STATUS_CHANGED", "Follow-up completed", "FOLLOW_UP", f4.id(),
                    "Confirmed", "Completed",
                    "Confirmed receipt of printed summary with Ruth Blake.",
                    "CareRelay (local)", true, DateTimeUtil.formatIso(now.minusDays(2)));

            metaRepository.put(META_DEMO_LOADED, DateTimeUtil.nowIso());
        });
    }

    public void clearAllDemoDataConfirmed() {
        auth.requireWorkspaceCoordinator();
        db.runInTransaction(conn -> {
            try (Statement stmt = conn.createStatement()) {
                stmt.execute("DELETE FROM people WHERE demo_data = 1");
                stmt.execute("DELETE FROM app_meta WHERE meta_key = 'demo_data_loaded'");
            }
            auditService.record(null, "Workspace", "Care Coordinator (Demo)", Role.CARE_COORDINATOR,
                    "DEMO_DATA_CLEARED", "Cleared fictional demo profiles", "WORKSPACE", "", "", "",
                    "Removed demo profiles and their dependent records. Prior audit history retained.", "CareRelay (local)", true);
        });
    }

    private Person createPerson(String id, String name, String tag, String contact, String lang,
                                String window, String note, String clinic, String nextAppt, String created) {
        Person p = new Person(id, name, tag, contact, lang, window, note, clinic, nextAppt, true, created, created);
        personRepository.insert(p);
        return p;
    }

    private CareCircleMember addMember(String id, String personId, String name, Role role, String rel, String pref) {
        CareCircleMember m = new CareCircleMember(id, personId, name, role, rel, pref, true);
        careCircleRepository.insert(m);
        return m;
    }
}
