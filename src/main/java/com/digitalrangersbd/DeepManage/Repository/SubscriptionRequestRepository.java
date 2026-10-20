package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.SubscriptionRequest;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface SubscriptionRequestRepository extends JpaRepository<SubscriptionRequest, String> {

    /** All requests for a given tenant, newest first. */
    List<SubscriptionRequest> findByTenantIdOrderByRequestedAtDesc(String tenantId);

    /** The most recent request from a tenant, regardless of status. */
    Optional<SubscriptionRequest> findFirstByTenantIdOrderByRequestedAtDesc(String tenantId);

    /** All pending requests — used by admin approval flow. */
    List<SubscriptionRequest> findByStatusOrderByRequestedAtAsc(SubscriptionStatus status);

    List<SubscriptionRequest> findAllByOrderByRequestedAtDesc();

    long countByStatus(SubscriptionStatus status);
}
