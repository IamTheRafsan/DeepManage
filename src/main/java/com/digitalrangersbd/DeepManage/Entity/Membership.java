package com.digitalrangersbd.DeepManage.Entity;

import com.digitalrangersbd.DeepManage.Enum.MembershipStatus;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.JoinTable;
import jakarta.persistence.ManyToMany;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;
import java.util.HashSet;
import java.util.Set;

/**
 * Grants one {@link Account} access to one {@link Tenant}, with the roles it
 * holds there.
 *
 * <p><strong>Deliberately not a {@code BaseEntity}.</strong> Every other table
 * inherits {@code @TenantId} and is silently filtered to the current tenant.
 * That would be fatal here: signing in has to answer "which businesses does
 * this account belong to?" <em>before</em> any tenant is established, and a
 * filtered query would return nothing. Membership is the bridge between the
 * platform level and the tenant level, so it lives at the platform level and
 * carries {@code tenantId} as an ordinary column that queries filter on
 * explicitly.
 *
 * <p>Roles are held here rather than on {@link User} because permissions are
 * per-business: the same person may own one shop and have read-only access to
 * another. {@link Role} <em>is</em> tenant-scoped, so the roles loaded through
 * this association are automatically confined to the active tenant.
 */
@Entity
@Table(
        name = "membership",
        uniqueConstraints = @UniqueConstraint(
                name = "uk_membership_account_tenant",
                columnNames = {"account_id", "tenant_id"}))
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class Membership {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "account_id", nullable = false)
    private Account account;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "tenant_id", nullable = false)
    private Tenant tenant;

    /**
     * The tenant-local {@link User} row representing this person inside this
     * business. Audit columns ({@code created_by_id}, {@code updated_by_id}) and
     * every existing foreign key point at {@code User}, so keeping this link
     * lets all of that carry on working untouched.
     */
    @Column(name = "user_id", length = 100)
    private String userId;

    @ManyToMany(fetch = FetchType.EAGER)
    @JoinTable(
            name = "membership_role",
            joinColumns = @JoinColumn(name = "membership_id"),
            inverseJoinColumns = @JoinColumn(name = "role_id"))
    private Set<Role> roles = new HashSet<>();

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private MembershipStatus status = MembershipStatus.ACTIVE;

    @Column(updatable = false)
    private Instant createdAt;

    private Instant updatedAt;

    /** True when this membership may currently be selected and acted through. */
    public boolean isUsable() {
        return status == MembershipStatus.ACTIVE
                && tenant != null
                && tenant.isUsable();
    }
}
