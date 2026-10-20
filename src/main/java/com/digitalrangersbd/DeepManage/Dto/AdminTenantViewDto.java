package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;
import com.digitalrangersbd.DeepManage.Enum.TenantStatus;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.Instant;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminTenantViewDto {
    private String tenantId;
    private String name;
    private String slug;
    private TenantStatus status;
    private SubscriptionTier subscriptionTier;
    private SubscriptionStatus subscriptionStatus;
    private Instant subscriptionExpiresAt;
    private boolean isPro;
    private Instant createdAt;
}
