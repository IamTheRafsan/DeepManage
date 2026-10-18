package com.digitalrangersbd.DeepManage.Enum;

public enum SubscriptionStatus {

    /** No active subscription — free tier. */
    NONE,

    /** Payment submitted; waiting for admin to verify. Premium features still locked. */
    PENDING,

    /** Admin approved. Premium features unlocked until {@code subscription_expires_at}. */
    ACTIVE,

    /** 30-day window passed. Premium features locked again. */
    EXPIRED,

    /**
     * Admin rejected this payment request.
     * The tenant must wait 5 days before re-submitting.
     */
    REJECTED
}
