package com.salesync.auth.service;

import com.salesync.auth.domain.AuditEventType;
import com.salesync.auth.domain.AuditLog;
import com.salesync.auth.repository.AuditLogRepository;
import com.salesync.auth.security.AuthUser;
import jakarta.servlet.http.HttpServletRequest;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.web.context.request.RequestContextHolder;
import org.springframework.web.context.request.ServletRequestAttributes;

@Service
public class AuditService {

    private static final Logger log = LoggerFactory.getLogger(AuditService.class);

    private final AuditLogRepository auditLogRepository;

    public AuditService(AuditLogRepository auditLogRepository) {
        this.auditLogRepository = auditLogRepository;
    }

    /**
     * Log a successful action performed by an authenticated user.
     *
     * @param eventType    what happened
     * @param actor        the authenticated principal
     * @param branchId     the branch affected by the action (may differ from actor's branch for SUPER_ADMIN)
     * @param entityType   upper-case noun — USER, PRODUCT, TRANSACTION, etc.
     * @param entityId     primary key of the affected record
     * @param entityName   human-readable label for the record
     * @param details      optional JSON string with change details
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(
            AuditEventType eventType,
            AuthUser actor,
            Long branchId,
            String entityType,
            Long entityId,
            String entityName,
            String details) {

        AuditLog entry = new AuditLog();
        entry.setEventType(eventType.name());
        entry.setOutcome("SUCCESS");
        entry.setActorId(actor.getId());
        entry.setActorUsername(actor.getUsername());
        entry.setActorBranchId(actor.getBranchId());
        entry.setBranchId(branchId);
        entry.setEntityType(entityType);
        entry.setEntityId(entityId);
        entry.setEntityName(entityName);
        entry.setDetails(details);
        entry.setIpAddress(resolveClientIp());
        entry.setCreatedAt(Instant.now());
        auditLogRepository.save(entry);

        log.info("Audit Event [{}]: Triggered by user '{}' on entity {} (ID: {}) in branch ID: {}. Outcome: SUCCESS. Details: {}", 
                eventType.name(), actor.getUsername(), entityType, entityId, branchId, details);
    }

    /**
     * Convenience overload — uses the actor's own branch as the affected branch.
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void log(
            AuditEventType eventType,
            AuthUser actor,
            String entityType,
            Long entityId,
            String entityName,
            String details) {
        log(eventType, actor, actor.getBranchId(), entityType, entityId, entityName, details);
    }

    /**
     * Log a failure that occurred before or without a valid authenticated principal
     * (e.g. bad credentials, disabled account).
     *
     * @param eventType     the event that was attempted
     * @param actorUsername the username submitted in the request
     * @param failureReason short description from the exception
     */
    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void logFailure(AuditEventType eventType, String actorUsername, String failureReason) {
        AuditLog entry = new AuditLog();
        entry.setEventType(eventType.name());
        entry.setOutcome("FAILURE");
        entry.setActorUsername(actorUsername != null ? actorUsername : "<unknown>");
        entry.setFailureReason(truncate(failureReason, 500));
        entry.setIpAddress(resolveClientIp());
        entry.setCreatedAt(Instant.now());
        auditLogRepository.save(entry);

        log.info("Audit Failure [{}]: User '{}' attempt failed. Reason: '{}'", 
                eventType.name(), actorUsername, truncate(failureReason, 500));
    }

    // -----------------------------------------------------------------------
    // Internal helpers
    // -----------------------------------------------------------------------

    /** Extract the real client IP, honouring X-Forwarded-For when present. */
    private String resolveClientIp() {
        try {
            ServletRequestAttributes attrs =
                    (ServletRequestAttributes) RequestContextHolder.getRequestAttributes();
            if (attrs == null) {
                return null;
            }
            HttpServletRequest request = attrs.getRequest();
            String xff = request.getHeader("X-Forwarded-For");
            if (xff != null && !xff.isBlank()) {
                return xff.split(",")[0].trim();
            }
            return request.getRemoteAddr();
        } catch (Exception ignored) {
            log.warn("Failed to resolve client IP: {}", ignored.getMessage(), ignored);
            return null;
        }
    }

    private String truncate(String value, int maxLength) {
        if (value == null) return null;
        return value.length() <= maxLength ? value : value.substring(0, maxLength);
    }

    // -----------------------------------------------------------------------
    // Details builders — produce compact JSON strings without extra dependencies
    // -----------------------------------------------------------------------

    public static String details(Object... keyValuePairs) {
        StringBuilder sb = new StringBuilder("{");
        for (int i = 0; i < keyValuePairs.length - 1; i += 2) {
            if (i > 0) sb.append(", ");
            sb.append('"').append(keyValuePairs[i]).append("\": ");
            Object val = keyValuePairs[i + 1];
            if (val == null) {
                sb.append("null");
            } else if (val instanceof Number || val instanceof Boolean) {
                sb.append(val);
            } else {
                sb.append('"').append(val.toString().replace("\"", "\\\"")).append('"');
            }
        }
        sb.append('}');
        return sb.toString();
    }
}
