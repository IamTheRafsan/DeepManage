package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Notification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query(value = """
        SELECT * FROM notification n
        WHERE (
            n.target_audience = 'ALL'
            OR FIND_IN_SET(:tenantId, REPLACE(n.target_tenant_ids, ' ', '')) > 0
            OR n.tenant_id = :tenantId
        )
        AND n.deleted = false
        ORDER BY n.id DESC
    """, nativeQuery = true)
    List<Notification> findNotificationsForTenant(@Param("tenantId") String tenantId);

    List<Notification> findAllByOrderByIdDesc();
}
