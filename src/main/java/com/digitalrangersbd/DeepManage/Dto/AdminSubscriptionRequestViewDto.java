package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminSubscriptionRequestViewDto {
    private String requestId;
    private String tenantId;
    private String shopName;
    private String shopSlug;
    private String bkashSenderNumber;
    private String bkashTransactionRef;
    private BigDecimal amount;
    private int months;
    private SubscriptionStatus status;
    private String adminNote;
    private Instant requestedAt;
    private Instant reviewedAt;
}
