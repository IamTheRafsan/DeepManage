package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.time.LocalDate;
import java.util.List;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ProfitLossReportDto {
    // Date range
    private LocalDate startDate;
    private LocalDate endDate;

    // Revenue (Sales)
    private double totalRevenue;
    private int totalSalesCount;
    private double averageSaleValue;

    // COGS (Purchases)
    private double totalCogs;
    private int totalPurchasesCount;
    private double averagePurchaseValue;

    // Gross Profit
    private double grossProfit;
    private double grossProfitMargin;

    // Operating Expenses
    private double totalExpenses;
    private int totalExpensesCount;
    private double averageExpense;

    // Operating Profit
    private double operatingProfit;
    private double operatingProfitMargin;

    // Other Income (Deposits)
    private double totalDeposits;
    private int totalDepositsCount;
    private double averageDeposit;

    // Net Profit
    private double netProfit;
    private double netProfitMargin;

    // Breakdowns
    private List<ProfitLossExpenseCategoryDto> expenseBreakdown;
    private List<ProfitLossDepositCategoryDto> depositBreakdown;
}