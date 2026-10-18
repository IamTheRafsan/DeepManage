package com.digitalrangersbd.DeepManage.Entity;

import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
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

import java.math.BigDecimal;
import java.time.Instant;

/**
 * A tenant's request to activate or renew the PROFESSIONAL subscription.
 *
 * <p>The tenant submits this after making a bKash "send money" payment to the
 * platform's registered number. An admin reviews it and either approves
 * (setting the tenant's subscription to ACTIVE for 30 days) or rejects it
 * (starting a 5-day cooldown before re-submission is allowed).
 *
 * <p>Platform-level — does NOT extend {@link BaseEntity}. The tenant filter
 * would hide every request from admin queries if this had a {@code tenant_id}.
 */
@Entity
@Table(name = "subscription_request")
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SubscriptionRequest {

    @Id
    @Column(name = "request_id", length = 36, nullable = false, updatable = false)
    private String requestId;

    /** The business requesting the subscription. */
    @Column(name = "tenant_id", length = 36, nullable = false)
    private String tenantId;

    /** bKash number the payment was sent FROM (for admin verification). */
    @Column(name = "bkash_sender_number", length = 20, nullable = false)
    private String bkashSenderNumber;

    /** Transaction reference / last 4 digits the user noted from bKash. */
    @Column(name = "bkash_transaction_ref", length = 100)
    private String bkashTransactionRef;

    /** Amount the user claims to have sent. Should match the plan price (299). */
    @Column(name = "amount", precision = 10, scale = 2)
    private BigDecimal amount;

    /** How many months the tenant is paying for (always 1 for now). */
    @Column(name = "months", nullable = false)
    private int months = 1;

    /**
     * Status of this specific request.
     * Starts as PENDING; admin sets it to ACTIVE (approved) or REJECTED.
     */
    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private SubscriptionStatus status = SubscriptionStatus.PENDING;

    /** Optional note from admin when rejecting (shown to user). */
    @Column(name = "admin_note", length = 500)
    private String adminNote;

    @Column(name = "requested_at", nullable = false, updatable = false)
    private Instant requestedAt;

    @Column(name = "reviewed_at")
    private Instant reviewedAt;
}
