package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;
import com.digitalrangersbd.DeepManage.Enum.TenantStatus;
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

    // Activity & Progress tracking
    private long productCount;
    private long saleCount;
    private BigDecimal totalSalesVolume;
    private long userCount;
    private Instant lastActivityAt;

    public AdminTenantViewDto(String tenantId, String name, String slug, TenantStatus status,
                              SubscriptionTier subscriptionTier, SubscriptionStatus subscriptionStatus,
                              Instant subscriptionExpiresAt, boolean isPro, Instant createdAt) {
        this.tenantId = tenantId;
        this.name = name;
        this.slug = slug;
        this.status = status;
        this.subscriptionTier = subscriptionTier;
        this.subscriptionStatus = subscriptionStatus;
        this.subscriptionExpiresAt = subscriptionExpiresAt;
        this.isPro = isPro;
        this.createdAt = createdAt;
        this.productCount = 0;
        this.saleCount = 0;
        this.totalSalesVolume = BigDecimal.ZERO;
        this.userCount = 0;
        this.lastActivityAt = createdAt;
    }
}
