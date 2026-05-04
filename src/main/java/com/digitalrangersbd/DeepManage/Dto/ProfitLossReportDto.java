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

    // Filter period
    private LocalDate startDate;
    private LocalDate endDate;

    // Revenue (Sales)
    private double totalRevenue;
    private long totalSalesCount;

    // Cost of Goods Sold (Purchases)
    private double totalCogs;
    private long totalPurchasesCount;

    // Gross Profit
    private double grossProfit;
    private double grossProfitMargin;

    // Expenses
    private double totalExpenses;
    private long totalExpensesCount;

    // Deposits (Other Income)
    private double totalDeposits;
    private long totalDepositsCount;

    // Net Profit
    private double netProfit;
    private double netProfitMargin;

    // Breakdowns
    private List<ProfitLossExpenseCategoryDto> expenseBreakdown;
    private List<ProfitLossDepositCategoryDto> depositBreakdown;

}
