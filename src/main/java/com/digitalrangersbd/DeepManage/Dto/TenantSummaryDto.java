package com.digitalrangersbd.DeepManage.Dto;

import java.util.List;

/**
 * One business as it appears in the picker after signing in, and in the
 * switcher afterwards.
 *
 * <p>Carries only what the client needs to render a choice. In particular it
 * carries no business data — this is returned before a tenant has been selected,
 * when the caller is not yet authorised to see anything inside any of them.
 *
 * @param selectable false for an invitation not yet accepted, or a business that
 *                   is suspended or closed. Shown greyed out rather than hidden,
 *                   so the reason is visible instead of the business seeming to
 *                   have vanished.
 */
public record TenantSummaryDto(
        String tenantId,
        String name,
        String slug,
        String status,
        List<String> roles,
        boolean selectable) {
}
