package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.AuditLog;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.time.LocalDate;

public interface AuditLogRepository extends JpaRepository<AuditLog, Long> {
    Page<AuditLog> findAllByOrderByIdDesc(Pageable pageable);
    Page<AuditLog> findByEntityTypeOrderByIdDesc(String entityType, Pageable pageable);
    Page<AuditLog> findByEntityTypeAndEntityIdOrderByIdDesc(String entityType, Long entityId, Pageable pageable);
    Page<AuditLog> findByUserIdOrderByIdDesc(String userId, Pageable pageable);

    @Query("""
        SELECT a FROM AuditLog a
        WHERE (:entityType IS NULL OR a.entityType = :entityType)
          AND (:entityId   IS NULL OR a.entityId = :entityId)
          AND (:action     IS NULL OR a.action = :action)
          AND (:userId     IS NULL OR a.userId = :userId)
          AND (:startDate  IS NULL OR a.created_date >= :startDate)
          AND (:endDate    IS NULL OR a.created_date <= :endDate)
        ORDER BY a.id DESC
    """)
    Page<AuditLog> findByFilters(@Param("entityType") String entityType,
                                 @Param("entityId") Long entityId,
                                 @Param("action") String action,
                                 @Param("userId") String userId,
                                 @Param("startDate") LocalDate startDate,
                                 @Param("endDate") LocalDate endDate,
                                 Pageable pageable);
}