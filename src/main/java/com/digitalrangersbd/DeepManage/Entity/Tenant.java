package com.digitalrangersbd.DeepManage.Entity;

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

    @Column(updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    /** True when the tenant is entitled to use the API right now. */
    public boolean isUsable() {
        return status == TenantStatus.TRIAL || status == TenantStatus.ACTIVE;
    }
}
