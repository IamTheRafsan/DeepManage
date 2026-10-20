package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Tenant;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

/**
 * Platform-level registry of businesses.
 *
 * <p>{@link Tenant} is not tenant-scoped, so nothing here is filtered — these
 * queries have to work before any tenant is established.
 */
@Repository
public interface TenantRepository extends JpaRepository<Tenant, String> {

    Optional<Tenant> findBySlug(String slug);

    boolean existsBySlug(String slug);

    java.util.List<Tenant> findAllByOrderByCreatedAtDesc();

    long countBySubscriptionTierAndSubscriptionStatus(com.digitalrangersbd.DeepManage.Enum.SubscriptionTier tier, com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus status);
}
