package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;

import java.time.Instant;

/**
 * Returned to the Flutter app on every login and subscription status poll.
 * The app uses this to decide which screens to lock or unlock.
 */
public record SubscriptionStatusDto(

        /** Current plan tier: BASIC or PROFESSIONAL. */
        SubscriptionTier tier,

        /**
         * Current subscription status.
         * NONE    → never requested / no subscription.
         * PENDING → payment submitted, waiting for admin review.
         * ACTIVE  → professional access unlocked.
         * EXPIRED → 30-day window has passed.
         * REJECTED → last request was rejected.
         */
        SubscriptionStatus status,

        /** When the current subscription expires. Null unless ACTIVE. */
        Instant expiresAt,

        /**
         * When the tenant can re-submit after a rejection or expiry.
         * Null unless status is REJECTED or EXPIRED within 5-day cooldown.
         */
        Instant cooldownUntil,

        /** Whether the tenant currently has full professional access right now. */
        boolean isProfessional,

        /**
         * Price per month in BDT. Hardcoded 299 for now;
         * exposed here so the app can display it without a separate call.
         */
        int pricePerMonth
) {}
