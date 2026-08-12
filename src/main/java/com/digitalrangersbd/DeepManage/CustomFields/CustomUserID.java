package com.digitalrangersbd.DeepManage.CustomFields;

import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.id.IdentifierGenerator;

/**
 * Generates tenant-scoped user IDs.
 *
 * <p>The original implementation queried {@code ORDER BY user_id DESC LIMIT 1}
 * across the whole table. Once two businesses share the backend that produces
 * colliding primary keys: both tenants start at {@code ...User0001} and the
 * second insert fails with a duplicate-key error.
 *
 * <p>Fix: the query is HQL, so Hibernate's {@code @TenantId} appends the tenant
 * predicate itself and each business gets an independent counter. The prefix
 * embeds the first eight characters of the tenant UUID so IDs stay readable and
 * sortable within a tenant.
 *
 * <p>HQL rather than the native SQL this used to build by hand: that string
 * concatenated the tenant id into the statement and quoted {@code `user`} with
 * MySQL backticks, which no other database accepts — the generator worked in
 * production and threw "Table USER not found" under the H2 test datasource, so
 * nothing that creates a user could be covered by a test.
 *
 * <p>Known limitation: reading the maximum and adding one is not atomic. Two
 * users created concurrently <em>within the same business</em> can compute the
 * same id, and one insert then fails on the primary key. The window is small
 * and the failure is safe (a rejected insert, never a cross-tenant write), but
 * a counter row locked {@code FOR UPDATE} is the durable fix.
 */
public class CustomUserID implements IdentifierGenerator {

    @Override
    public Object generate(SharedSessionContractImplementor session, Object object) {
        // requireTenantId, not getTenantId: a user written outside a tenant would
        // otherwise be given an id derived from the UNSCOPED sentinel and land in
        // a tenant nobody can log into. Failing here makes that mistake loud.
        String tenantId = TenantContext.requireTenantId();
        String prefix = tenantId.replace("-", "").substring(0, 8) + "User";

        // Tenant-filtered by @TenantId. IDs are zero-padded to a fixed width, so
        // the lexical maximum is also the numeric one.
        String lastId = session.createQuery(
                        "select max(u.user_id) from User u", String.class)
                .uniqueResult();

        int next = 1;
        if (lastId != null && lastId.startsWith(prefix)) {
            next = Integer.parseInt(lastId.substring(prefix.length())) + 1;
        }
        return prefix + String.format("%04d", next);
    }
}
