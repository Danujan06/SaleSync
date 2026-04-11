package com.salesync.auth.web;

import com.salesync.auth.domain.AuditLog;
import com.salesync.auth.domain.RoleName;
import com.salesync.auth.repository.AuditLogRepository;
import com.salesync.auth.security.AuthUser;
import com.salesync.common.dto.AuditLogResponse;
import java.time.Instant;
import java.util.List;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/audit-logs")
@PreAuthorize("hasAnyRole('SUPER_ADMIN', 'BRANCH_MANAGER')")
public class AuditController {

    private static final int DEFAULT_LIMIT = 200;
    private static final int MAX_LIMIT = 500;

    private final AuditLogRepository auditLogRepository;

    public AuditController(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    @GetMapping
    public List<AuditLogResponse> getAuditLogs(
            @AuthenticationPrincipal AuthUser currentUser,
            @RequestParam(required = false) Long branchId,
            @RequestParam(required = false) String eventType,
            @RequestParam(required = false) String actorUsername,
            @RequestParam(required = false) Instant from,
            @RequestParam(required = false) Instant to,
            @RequestParam(defaultValue = "200") int limit) {

        // Branch managers can only see their own branch's audit trail
        Long resolvedBranchId;
        if (currentUser.hasRole(RoleName.SUPER_ADMIN)) {
            resolvedBranchId = branchId; // null = all branches
        } else {
            Long ownBranch = currentUser.getBranchId();
            if (branchId != null && !branchId.equals(ownBranch)) {
                throw new AccessDeniedException("You can only view audit logs for your own branch");
            }
            resolvedBranchId = ownBranch;
        }

        int effectiveLimit = Math.min(Math.max(limit, 1), MAX_LIMIT);

        return auditLogRepository
                .findFiltered(resolvedBranchId, eventType, actorUsername, from, to, effectiveLimit)
                .stream()
                .map(this::toResponse)
                .toList();
    }

    private AuditLogResponse toResponse(AuditLog log) {
        return new AuditLogResponse(
                log.getId(),
                log.getEventType(),
                log.getOutcome(),
                log.getActorId(),
                log.getActorUsername(),
                log.getActorBranchId(),
                log.getBranchId(),
                log.getEntityType(),
                log.getEntityId(),
                log.getEntityName(),
                log.getDetails(),
                log.getIpAddress(),
                log.getFailureReason(),
                log.getCreatedAt());
    }
}
