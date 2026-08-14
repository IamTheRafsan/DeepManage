package com.digitalrangersbd.DeepManage.CustomFields;

import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import org.hibernate.engine.spi.SharedSessionContractImplementor;
import org.hibernate.id.IdentifierGenerator;

/**
 * Generates tenant-scoped role IDs.
 *
 * <p>See {@link CustomUserID} for the full explanation, including why this is
 * HQL rather than hand-built native SQL and the concurrency caveat. The same
 * cross-tenant collision bug existed here: {@code ORDER BY role_id DESC LIMIT 1}
 * scanned all tenants, so both businesses would start at {@code ...Role0001}.
 */
public class CustomRoleID implements IdentifierGenerator {

    @Override
    public Object generate(SharedSessionContractImplementor session, Object object) {
        String tenantId = TenantContext.requireTenantId();
        String prefix = tenantId.replace("-", "").substring(0, 8) + "Role";

        String lastId = session.createQuery(
                        "select max(r.role_id) from Role r", String.class)
                .uniqueResult();

        int next = 1;
        if (lastId != null && lastId.startsWith(prefix)) {
            next = Integer.parseInt(lastId.substring(prefix.length())) + 1;
        }
        return prefix + String.format("%04d", next);
    }
}
