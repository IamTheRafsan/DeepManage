package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;
import com.digitalrangersbd.DeepManage.Enum.TenantStatus;
import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class AdminUpdateTenantDto {
    private String name;
    private TenantStatus status;
    private SubscriptionTier subscriptionTier;
    private Integer extendDays;
}
