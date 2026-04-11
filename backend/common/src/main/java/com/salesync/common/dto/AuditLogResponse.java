package com.salesync.common.dto;

import java.time.Instant;

public record AuditLogResponse(
        Long id,
        String eventType,
        String outcome,
        Long actorId,
        String actorUsername,
        Long actorBranchId,
        Long branchId,
        String entityType,
        Long entityId,
        String entityName,
        String details,
        String ipAddress,
        String failureReason,
        Instant createdAt) {
}
