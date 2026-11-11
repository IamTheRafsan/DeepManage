package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class AdminStatsDto {
    private long totalTenants;
    private long activeProTenants;
    private long pendingRequests;
    private BigDecimal monthlyRevenue;
    private long totalUsers;
    private long activeUsers7Days;
    private long totalProducts;
    private long totalSales;
    private BigDecimal totalSalesVolume;
}
