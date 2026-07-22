package com.digitalrangersbd.DeepManage.Dto;

import lombok.Builder;
import lombok.Getter;
import lombok.Setter;

import java.util.ArrayList;
import java.util.List;

@Setter
@Getter
@Builder
public class DashboardSummaryDto {
    private double todaySales;
    private int todaySalesCount;
    private double todayPurchases;
    private int todayPurchasesCount;
    private double todayExpenses;
    private double todayDeposits;
    private long totalProducts;
    private long lowStockCount;
    private long outOfStockCount;
    private double totalSalesDue;
    private double totalPurchaseDue;
    private double todayProfit;
    private double monthlySales;
    private double monthlyProfit;
    @Builder.Default
    private List<LowStockAlertDto> lowStockAlerts = new ArrayList<>();
}
