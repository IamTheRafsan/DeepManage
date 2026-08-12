package com.digitalrangersbd.DeepManage.JWT;

import java.util.function.Supplier;

/**
 * Holds the tenant the current request belongs to.
 *
 * <p>Mirrors {@link UserContext}, which already proves the pattern fits this
 * application: there are no {@code @Scheduled} tasks, no {@code @Async} methods
 * and no thread pools, so every unit of work runs on the request thread that
 * {@code JwtAuthFilter} populated.
 *
 * <p>When nothing has been set, {@link #getTenantId()} returns
 * {@link #UNSCOPED} rather than {@code null}. That value is deliberately one no
 * real tenant can hold, so a tenant-scoped query that escapes a request context
 * returns <em>nothing</em> instead of returning <em>everything</em>. Failing
 * closed matters here: the alternative failure mode is one business reading
 * another's books.
 */
public final class TenantContext {

    /**
     * Sentinel for "no tenant established". Matches no row. Contains characters
     * that tenant id generation never produces, so it cannot collide.
     */
    public static final String UNSCOPED = "__unscoped__";

    private static final ThreadLocal<String> currentTenantId = new ThreadLocal<>();

    private TenantContext() {
    }

    public static void setTenantId(String tenantId) {
        currentTenantId.set(tenantId);
    }

    /** Never {@code null}; {@link #UNSCOPED} when unset. */
    public static String getTenantId() {
        String tenantId = currentTenantId.get();
        return tenantId == null ? UNSCOPED : tenantId;
    }

    /** True when a real tenant has been established for this thread. */
    public static boolean isScoped() {
        String tenantId = currentTenantId.get();
        return tenantId != null && !UNSCOPED.equals(tenantId);
    }

    /**
     * The tenant, or a thrown exception if there isn't one. For code paths that
     * have no meaningful behaviour outside a tenant and should not quietly
     * operate on an empty result set.
     */
    public static String requireTenantId() {
        if (!isScoped()) {
            throw new IllegalStateException(
                    "No tenant is bound to the current thread. This code must run "
                            + "inside an authenticated request or within TenantContext.runAs(...).");
        }
        return currentTenantId.get();
    }

    public static void clear() {
        currentTenantId.remove();
    }

    /**
     * Runs {@code action} scoped to {@code tenantId}, restoring the previous
     * value afterwards.
     *
     * <p>Needed wherever work happens outside a normal authenticated request:
     * provisioning a brand-new business during signup (whose rows must be
     * written under its own tenant before anyone can log into it), and tests
     * that assert isolation between two tenants.
     */
    public static <T> T runAs(String tenantId, Supplier<T> action) {
        String previous = currentTenantId.get();
        currentTenantId.set(tenantId);
        try {
            return action.get();
        } finally {
            if (previous == null) {
                currentTenantId.remove();
            } else {
                currentTenantId.set(previous);
            }
        }
    }

    public static void runAs(String tenantId, Runnable action) {
        runAs(tenantId, () -> {
            action.run();
            return null;
        });
    }
}
