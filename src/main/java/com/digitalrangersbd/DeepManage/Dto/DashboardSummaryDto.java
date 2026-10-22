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
    private long totalCategories;
    private long totalBrands;
    @Builder.Default
    private Integer setup = 0;
    private long lowStockCount;
    private long outOfStockCount;
    private double totalSalesDue;
    private double totalPurchaseDue;
    private double todayProfit;
    private double monthlySales;
    private double monthlyProfit;
    @Builder.Default
    private List<LowStockAlertDto> lowStockAlerts = new ArrayList<>();
    // Gross sales for the last 7 calendar days, oldest first, ending today. Always 7 entries.
    @Builder.Default
    private List<Double> revenueTrend = new ArrayList<>();
    // Five most recent sales / purchases for the activity feed, newest first.
    @Builder.Default
    private List<RecentTransactionDto> recentSales = new ArrayList<>();
    @Builder.Default
    private List<RecentTransactionDto> recentPurchases = new ArrayList<>();
    // Five best-selling products (all-time) by quantity sold.
    @Builder.Default
    private List<TopProductDto> topProducts = new ArrayList<>();
}
