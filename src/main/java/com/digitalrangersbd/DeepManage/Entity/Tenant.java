package com.digitalrangersbd.DeepManage.Entity;

import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;
import com.digitalrangersbd.DeepManage.Enum.TenantStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

/**
 * One business using the platform. The unit of data isolation: every row in
 * every other table belongs to exactly one of these.
 *
 * <p>Deliberately does <strong>not</strong> extend {@link BaseEntity}. The
 * tenant registry is platform-level data — giving it a {@code tenant_id} would
 * make it invisible to itself, since the tenant filter would exclude the very
 * row needed to establish the tenant.
 */
@Entity
@Table(name = "tenant")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Tenant {

    /**
     * Assigned at registration; appears in every JWT and in the
     * {@code tenant_id} column of every other table. Never reused.
     */
    @Id
    @Column(name = "tenant_id", length = 36, nullable = false, updatable = false)
    private String tenantId;

    /** Business name as the owner typed it. Not unique — two real shops may share a name. */
    @Column(nullable = false)
    private String name;

    /**
     * URL-safe short identifier, unique across the platform. Used as the prefix
     * for human-readable per-tenant ids, replacing the old global
     * {@code GlobalVariables.ShopName} constant.
     */
    @Column(nullable = false, unique = true, length = 40)
    private String slug;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private TenantStatus status = TenantStatus.TRIAL;

    @Column(length = 40)
    private String plan;

    // ── Subscription ──────────────────────────────────────────────────────────

    /**
     * Which plan this tenant is on.
     * Defaults to BASIC (free) for all new signups.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionTier subscriptionTier = SubscriptionTier.BASIC;

    /**
     * Current state of the PROFESSIONAL subscription.
     * NONE means the tenant has never requested or has no active subscription.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus subscriptionStatus = SubscriptionStatus.NONE;

    /** When the current PROFESSIONAL subscription expires. Null for BASIC tenants. */
    @Column(name = "subscription_expires_at")
    private Instant subscriptionExpiresAt;

    /** When the last subscription request was reviewed (approved or rejected) by admin. */
    @Column(name = "subscription_reviewed_at")
    private Instant subscriptionReviewedAt;

    /**
     * After a REJECTED request, the tenant cannot re-submit until this timestamp.
     * Set to {@code now + 5 days} on rejection.
     */
    @Column(name = "subscription_cooldown_until")
    private Instant subscriptionCooldownUntil;

    @Column(name = "setup")
    private Integer setup = 0;

    @Column(updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    /** True when the tenant is entitled to use the API right now. */
    public boolean isUsable() {
        return status == TenantStatus.TRIAL || status == TenantStatus.ACTIVE;
    }

    /**
     * True when this tenant currently has an active PROFESSIONAL subscription.
     * Preserves Pro entitlement while an already-active subscriber awaits approval
     * of an early renewal request.
     */
    public boolean isProfessional() {
        return subscriptionTier == SubscriptionTier.PROFESSIONAL
                && (subscriptionStatus == SubscriptionStatus.ACTIVE
                    || subscriptionStatus == SubscriptionStatus.PENDING)
                && subscriptionExpiresAt != null
                && subscriptionExpiresAt.isAfter(Instant.now());
    }
}
