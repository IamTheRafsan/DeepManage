package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Membership;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

/**
 * Which accounts may act in which businesses.
 *
 * <p>{@link Membership} is platform-level, so none of these queries are
 * tenant-filtered — they have to answer "which businesses does this account
 * belong to?" before a tenant exists. Every method therefore takes the account
 * (and usually the tenant) explicitly; there is no ambient scoping to fall back
 * on, and forgetting a parameter here would be a real cross-tenant hole.
 */
@Repository
public interface MembershipRepository extends JpaRepository<Membership, Long> {

    /**
     * Businesses this account can choose between at sign-in. Fetches the tenant
     * because the caller needs its name and status to build the picker.
     */
    @Query("""
        SELECT m FROM Membership m
        JOIN FETCH m.tenant
        WHERE m.account.accountId = :accountId
    """)
    List<Membership> findAllForAccount(@Param("accountId") String accountId);

    /**
     * The single membership authorising this account in this business, with
     * roles and permissions attached.
     *
     * <p>Loaded on every authenticated request so that revoking a membership or
     * suspending a business takes effect immediately, rather than whenever the
     * access token happens to expire.
     */
    @Query("""
        SELECT m FROM Membership m
        JOIN FETCH m.tenant
        LEFT JOIN FETCH m.roles r
        WHERE m.account.accountId = :accountId
          AND m.tenant.tenantId = :tenantId
    """)
    Optional<Membership> findForAccountAndTenant(
            @Param("accountId") String accountId,
            @Param("tenantId") String tenantId);

    /**
     * The membership behind a tenant-local {@code User} row, with its roles.
     *
     * <p>Keyed on {@code userId} rather than the account because every
     * permission check in the application already carries a user id — the value
     * {@code UserContext} holds for the current request. Resolving permissions
     * through the membership rather than through {@code User} is what keeps them
     * per-business: the same person may own one shop and be read-only in another.
     */
    @Query("""
        SELECT m FROM Membership m
        JOIN FETCH m.tenant
        LEFT JOIN FETCH m.roles r
        WHERE m.userId = :userId
          AND m.tenant.tenantId = :tenantId
    """)
    Optional<Membership> findForUserAndTenant(
            @Param("userId") String userId,
            @Param("tenantId") String tenantId);

    boolean existsByAccount_AccountIdAndTenant_TenantId(String accountId, String tenantId);

    long countByTenant_TenantId(String tenantId);

    @Query("""
        SELECT m FROM Membership m
        JOIN FETCH m.tenant
        LEFT JOIN FETCH m.roles r
        WHERE m.userId = :userId
    """)
    Optional<Membership> findByUserId(@Param("userId") String userId);

    /**
     * The people in this business who currently draw permissions from this role.
     *
     * <p>Restricted to {@code ACTIVE} on purpose. A revoked membership cannot
     * authenticate at all, so a role it still references grants nothing and must
     * not stand in the way of deleting that role — otherwise every staff member
     * ever removed would permanently pin the role they used to hold.
     */
    @Query("""
        SELECT m FROM Membership m
        JOIN m.roles r
        WHERE r.role_id = :roleId
          AND m.tenant.tenantId = :tenantId
          AND m.status = com.digitalrangersbd.DeepManage.Enum.MembershipStatus.ACTIVE
    """)
    List<Membership> findActiveHoldersOfRole(
            @Param("roleId") String roleId,
            @Param("tenantId") String tenantId);
}
