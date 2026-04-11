package com.salesync.auth.repository;

import com.salesync.auth.domain.AuditLog;
import java.time.Instant;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {

    @Query("""
            SELECT a FROM AuditLog a
            WHERE (:branchId IS NULL
                       OR a.branchId = :branchId
                       OR a.actorBranchId = :branchId)
              AND (:eventType IS NULL OR a.eventType = :eventType)
              AND (:actorUsername IS NULL
                       OR LOWER(a.actorUsername) LIKE LOWER(CONCAT('%', :actorUsername, '%')))
              AND (:from IS NULL OR a.createdAt >= :from)
              AND (:to   IS NULL OR a.createdAt <= :to)
            ORDER BY a.createdAt DESC
            LIMIT :maxResults
            """)
    List<AuditLog> findFiltered(
            @Param("branchId") Long branchId,
            @Param("eventType") String eventType,
            @Param("actorUsername") String actorUsername,
            @Param("from") Instant from,
            @Param("to") Instant to,
            @Param("maxResults") int maxResults);
}
