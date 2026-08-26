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

    // Gross Revenue (before returns)
    private double grossRevenue;         // sum of sale item prices × quantities
    private int totalSalesCount;
    private double averageSaleValue;

    // Sale Returns
    private double totalSaleReturns;     // amount refunded from sale returns
    private int totalSaleReturnsCount;

    // Net Revenue = grossRevenue - totalSaleReturns
    private double totalRevenue;         // Net Revenue used for margin calculations

    // COGS = costPriceAtSale × qty sold (cost of goods actually sold; purchase returns NOT deducted)
    private double totalCogs;
    private int totalPurchasesCount;         // informational: # purchase records in period
    private double totalPurchaseReturns;     // informational only: value of purchase returns (does NOT reduce COGS)
    private double averagePurchaseValue;

    // Gross Profit = totalRevenue - totalCogs
    private double grossProfit;
    private double grossProfitMargin;

    // Operating Expenses
    private double totalExpenses;
    private int totalExpensesCount;
    private double averageExpense;

    // Operating Profit = grossProfit - totalExpenses
    private double operatingProfit;
    private double operatingProfitMargin;

    // Other Income (Deposits – shown separately, NOT in P&L trading calculation)
    private double totalDeposits;
    private int totalDepositsCount;
    private double averageDeposit;

    // Net Profit = operatingProfit (does NOT include deposits – those are financing items)
    private double netProfit;
    private double netProfitMargin;

    // Breakdowns
    private List<ProfitLossExpenseCategoryDto> expenseBreakdown;
    private List<ProfitLossDepositCategoryDto> depositBreakdown;
}