package com.carerelay.model;

public record CarePlanAcknowledgement(
        String id,
        String planVersionId,
        String personId,
        String memberId,
        String memberName,
        Role memberRole,
        boolean acknowledged,
        String note,
        String acknowledgedAt
) {
}
