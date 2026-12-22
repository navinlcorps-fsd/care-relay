package com.carerelay.service;

import com.carerelay.model.ActionItem;
import com.carerelay.model.AuditEvent;
import com.carerelay.model.CarePlanAcknowledgement;
import com.carerelay.model.FollowUpStatus;
import com.carerelay.model.FollowUpTask;
import com.carerelay.model.HandoffStatus;
import com.carerelay.model.MedicationHandoff;
import com.carerelay.model.OverviewMetrics;
import com.carerelay.model.Person;
import com.carerelay.repository.AuditRepository;
import com.carerelay.repository.CarePlanRepository;
import com.carerelay.repository.FollowUpRepository;
import com.carerelay.repository.MedicationHandoffRepository;
import com.carerelay.repository.PersonRepository;
import com.carerelay.util.DateTimeUtil;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

public class OverviewService {
    private final PersonRepository personRepository;
    private final AuthorizationService auth;
    private final AuditService audit;
    private final CarePlanRepository carePlanRepository;
    private final MedicationHandoffRepository handoffRepository;
    private final FollowUpRepository followUpRepository;
    private final AuditRepository auditRepository;

    public OverviewService(
            PersonRepository personRepository,
            CarePlanRepository carePlanRepository,
            MedicationHandoffRepository handoffRepository,
            FollowUpRepository followUpRepository,
            AuditRepository auditRepository, AuthorizationService auth, AuditService audit
    ) {
        this.personRepository = personRepository;
        this.auth = auth; this.audit = audit;
        this.carePlanRepository = carePlanRepository;
        this.handoffRepository = handoffRepository;
        this.followUpRepository = followUpRepository;
        this.auditRepository = auditRepository;
    }

    public OverviewMetrics computeMetrics() {
        LocalDate today = DateTimeUtil.today();
        int totalPeople = personNameMap().size();
        List<CarePlanAcknowledgement> pendingAcks = carePlanRepository.findPendingAcknowledgementsForLatestPlans().stream().filter(a -> auth.canView(a.personId(), com.carerelay.model.RecordType.CARE_PLAN)).toList();
        List<MedicationHandoff> handoffs = handoffRepository.findAll().stream().filter(h -> auth.canView(h.personId(), com.carerelay.model.RecordType.MEDICATION_HANDOFF)).toList();
        List<FollowUpTask> followUps = followUpRepository.findAll().stream().filter(f -> auth.canView(f.personId(), com.carerelay.model.RecordType.FOLLOW_UP)).toList();

        int handoffsPending = (int) handoffs.stream()
                .filter(h -> h.status() != HandoffStatus.SHARED_WITH_HOME)
                .count();
        int followUpsNeedingAction = (int) followUps.stream()
                .filter(f -> f.status() == FollowUpStatus.NEEDS_SCHEDULING || f.status() == FollowUpStatus.CONTACT_IN_PROGRESS)
                .count();
        int upcomingAppointments = (int) followUps.stream()
                .filter(f -> f.status() == FollowUpStatus.CONFIRMED)
                .count();
        int overdue = (int) followUps.stream()
                .filter(f -> f.isOverdue(today))
                .count();

        return new OverviewMetrics(
                totalPeople,
                followUpsNeedingAction,
                pendingAcks.size(),
                handoffsPending,
                upcomingAppointments,
                overdue
        );
    }

    public List<ActionItem> deriveActionItems(int limit) {
        Map<String, String> names = personNameMap();
        LocalDate today = DateTimeUtil.today();
        List<ActionItem> items = new ArrayList<>();

        // Group pending care-plan acknowledgements per person so Overview never shows duplicate cards
        Map<String, List<CarePlanAcknowledgement>> pendingByPerson = carePlanRepository
                .findPendingAcknowledgementsForLatestPlans()
                .stream().filter(a -> auth.canView(a.personId(), com.carerelay.model.RecordType.CARE_PLAN))
                .collect(Collectors.groupingBy(CarePlanAcknowledgement::personId, LinkedHashMap::new, Collectors.toList()));

        for (Map.Entry<String, List<CarePlanAcknowledgement>> entry : pendingByPerson.entrySet()) {
            String personId = entry.getKey();
            List<CarePlanAcknowledgement> acks = entry.getValue();
            String personName = names.getOrDefault(personId, "Demo Person");
            String memberList = acks.stream()
                    .map(a -> a.memberName() + " (" + a.memberRole().getDisplayName() + ")")
                    .collect(Collectors.joining(", "));
            String title = acks.size() == 1
                    ? "Care plan awaiting acknowledgement"
                    : acks.size() + " acknowledgements pending on latest plan";
            items.add(new ActionItem(
                    "ACT-ACK-" + personId,
                    "Care Plan",
                    "ATTENTION",
                    personId,
                    personName,
                    title,
                    "Pending from: " + memberList + ".",
                    "Review care plan",
                    "CARE_PLANS",
                    personId
            ));
        }

        for (MedicationHandoff h : handoffRepository.findAll().stream().filter(h -> auth.canView(h.personId(), com.carerelay.model.RecordType.MEDICATION_HANDOFF)).toList()) {
            if (h.status() == HandoffStatus.NEEDS_REVIEW || h.status() == HandoffStatus.CLARIFICATION_REQUESTED || h.status() == HandoffStatus.RECEIVED || h.status() == HandoffStatus.ACKNOWLEDGED) {
                String personName = names.getOrDefault(h.personId(), "Demo Person");
                items.add(new ActionItem(
                        "ACT-HOF-" + h.id(),
                        "Medication Handoff",
                        h.status() == HandoffStatus.CLARIFICATION_REQUESTED ? "HIGH" : "NORMAL",
                        h.personId(),
                        personName,
                        h.status() == HandoffStatus.CLARIFICATION_REQUESTED
                                ? "Clarification requested on handoff"
                                : h.status() == HandoffStatus.ACKNOWLEDGED ? "Acknowledged handoff awaiting sharing" : "Medication handoff awaiting review",
                        h.medicationLabel() + " from " + h.source() + " (" + h.status().getDisplayName() + "). Confirm unclear instructions with the clinician.",
                        "Review handoff",
                        "HANDOFFS",
                        h.id()
                ));
            }
        }

        for (FollowUpTask f : followUpRepository.findAll().stream().filter(f -> auth.canView(f.personId(), com.carerelay.model.RecordType.FOLLOW_UP)).toList()) {
            if (f.status() == FollowUpStatus.NEEDS_SCHEDULING || f.status() == FollowUpStatus.CONTACT_IN_PROGRESS) {
                String personName = names.getOrDefault(f.personId(), "Demo Person");
                boolean isOverdue = f.isOverdue(today);
                items.add(new ActionItem(
                        "ACT-FUP-" + f.id(),
                        "Follow-up",
                        isOverdue ? "HIGH" : "NORMAL",
                        f.personId(),
                        personName,
                        isOverdue ? "Overdue follow-up needs confirmation" : "Follow-up not yet confirmed",
                        f.title() + " — Assigned to " + f.ownerName() + " (due " + DateTimeUtil.formatDisplayDate(f.dueDate()) + ").",
                        "Coordinate follow-up",
                        "FOLLOW_UPS",
                        f.id()
                ));
            }
        }

        items.sort(java.util.Comparator.comparingInt((ActionItem i) -> switch (i.urgency()) {
            case "HIGH" -> 0; case "ATTENTION" -> 1; default -> 2;
        }).thenComparing(ActionItem::personName).thenComparing(ActionItem::id));
        return items.stream().limit(Math.max(0, limit)).toList();
    }

    public List<AuditEvent> getRecentActivity(int limit) {
        List<AuditEvent> all = audit.findAll();
        return all.size() <= limit ? all : all.subList(0, limit);
    }

    public List<FollowUpTask> getUpcomingFollowUps(int limit) {
        List<FollowUpTask> upcoming = followUpRepository.findAll().stream().filter(f -> auth.canView(f.personId(), com.carerelay.model.RecordType.FOLLOW_UP)).toList().stream()
                .filter(f -> !f.status().isTerminal())
                .toList();
        return upcoming.size() <= limit ? upcoming : upcoming.subList(0, limit);
    }

    public Map<String, String> personNameMap() {
        Map<String, String> map = new HashMap<>();
        for (Person p : personRepository.findAll()) {
            if (!auth.canView(p.id(), com.carerelay.model.RecordType.PERSON_PROFILE)) continue;
            map.put(p.id(), p.fullName());
        }
        return map;
    }
}
