package com.carerelay.model;

public record OverviewMetrics(
        int totalPeople,
        int followUpsNeedingAction,
        int pendingAcknowledgements,
        int handoffsAwaitingReview,
        int upcomingAppointments,
        int overdueFollowUps
) {
}
