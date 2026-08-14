package com.digitalrangersbd.DeepManage.JWT;

import org.hibernate.cfg.AvailableSettings;
import org.hibernate.context.spi.CurrentTenantIdentifierResolver;
import org.springframework.boot.autoconfigure.orm.jpa.HibernatePropertiesCustomizer;
import org.springframework.stereotype.Component;

import java.util.Map;

/**
 * Tells Hibernate which tenant the current unit of work belongs to.
 *
 * <p>This is what makes {@code @TenantId} on {@link
 * com.digitalrangersbd.DeepManage.Entity.BaseEntity} do its job: Hibernate
 * consults this resolver to append the tenant predicate when reading, and to
 * populate the column when writing. No service or repository code has to pass
 * the tenant around.
 *
 * <p>Also implements {@link HibernatePropertiesCustomizer} so it registers
 * itself — Spring Boot does not pick up a {@code CurrentTenantIdentifierResolver}
 * bean automatically.
 */
@Component
public class TenantIdentifierResolver
        implements CurrentTenantIdentifierResolver<String>, HibernatePropertiesCustomizer {

    @Override
    public String resolveCurrentTenantIdentifier() {
        // Never null: TenantContext returns its UNSCOPED sentinel when no tenant
        // has been established, which matches no rows.
        return TenantContext.getTenantId();
    }

    /**
     * {@code false} because a session may outlive a tenant change: registration
     * opens with no tenant bound and establishes one as it goes, and tests bind
     * a different tenant inside a single connection. Validating would throw
     * instead of simply resolving the new tenant.
     */
    @Override
    public boolean validateExistingCurrentSessions() {
        return false;
    }

    /**
     * Always {@code false} — there is no privileged tenant.
     *
     * <p>Hibernate skips the tenant restriction entirely for a "root" tenant.
     * This previously returned {@code true} for the UNSCOPED sentinel, on the
     * reasoning that startup query validation runs with no tenant bound. The
     * effect was the exact inverse of what {@link TenantContext} documents: a
     * query that escaped a request context did not match <em>no</em> rows, it
     * matched <em>every tenant's</em> rows, and {@code findById} returned other
     * businesses' records to whoever asked.
     *
     * <p>Returning {@code false} makes UNSCOPED an ordinary identifier that is
     * compared against {@code tenant_id} like any other. No row holds it, so
     * unbound queries return nothing and the failure is visibly empty data
     * rather than silently another company's books. Startup is unaffected:
     * {@link TenantContext#getTenantId()} never returns {@code null}, which is
     * the condition Hibernate actually rejects at boot.
     */
    @Override
    public boolean isRoot(String tenantId) {
        return false;
    }

    @Override
    public void customize(Map<String, Object> hibernateProperties) {
        hibernateProperties.put(AvailableSettings.MULTI_TENANT_IDENTIFIER_RESOLVER, this);
    }
}
