package com.digitalrangersbd.DeepManage.Dto;

import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * Submitted by the tenant when requesting PROFESSIONAL subscription activation.
 * The tenant must have already made the bKash payment before calling this endpoint.
 */
@Getter
@Setter
public class SubscriptionRequestDto {

    /** The bKash number used to send the payment. */
    @NotBlank(message = "bKash sender number is required")
    @Size(max = 20)
    private String bkashSenderNumber;

    /** Optional transaction reference / last 4 digits from bKash message. */
    @Size(max = 100)
    private String bkashTransactionRef;

    /** Amount sent. Must be at least 1 (actual validation 299 done in service). */
    @DecimalMin(value = "1.00", message = "Amount must be positive")
    private BigDecimal amount;

    /** Number of months paying for (currently always 1). */
    private int months = 1;
}
