package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.*;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/**
 * Profit & Loss Report Service
 *
 * Industry-standard P&L formula:
 *
 *   Gross Revenue       = sum(saleItem.price × saleItem.quantity)  [for matching sales]
 *   Sale Returns        = sum(returnItem.price × returnItem.quantity) [for matching returns]
 *   Net Revenue         = Gross Revenue - Sale Returns
 *
 *   COGS (net)          = sum(costPriceAtSale × qty sold) - purchase return value
 *                       (costPriceAtSale is the cost snapshot recorded at time of sale)
 *
 *   Gross Profit        = Net Revenue - COGS (net)
 *   Gross Profit Margin = Gross Profit / Net Revenue × 100
 *
 *   Operating Expenses  = Expenses in period (filtered by outlet/warehouse/category)
 *   Operating Profit    = Gross Profit - Operating Expenses
 *   Operating Margin    = Operating Profit / Net Revenue × 100
 *
 *   Net Profit          = Operating Profit   ← standard trading P&L (no deposit/financing items)
 *   Net Profit Margin   = Net Profit / Net Revenue × 100
 *
 *   Other Income        = Deposits shown separately for informational purposes
 *                         (capital injections / loans are financing flows, NOT trading income)
 */
@Service
@Transactional
public class ProfitLossReportService {

    private final SaleRepository saleRepository;
    private final PurchaseRepository purchaseRepository;
    private final ExpenseRepository expenseRepository;
    private final DepositRepository depositRepository;
    private final SaleReturnRepository saleReturnRepository;
    private final PurchaseReturnRepository purchaseReturnRepository;
    private final RoleAuthorization roleAuthorization;

    public ProfitLossReportService(SaleRepository saleRepository,
                                   PurchaseRepository purchaseRepository,
                                   ExpenseRepository expenseRepository,
                                   DepositRepository depositRepository,
                                   SaleReturnRepository saleReturnRepository,
                                   PurchaseReturnRepository purchaseReturnRepository,
                                   RoleAuthorization roleAuthorization) {
        this.saleRepository = saleRepository;
        this.purchaseRepository = purchaseRepository;
        this.expenseRepository = expenseRepository;
        this.depositRepository = depositRepository;
        this.saleReturnRepository = saleReturnRepository;
        this.purchaseReturnRepository = purchaseReturnRepository;
        this.roleAuthorization = roleAuthorization;
    }

    private void checkPermission() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewProfitLossReportPermission(userId)) {
            throw new SecurityException("User does not have permission to view profit & loss reports.");
        }
    }

    public ProfitLossReportDto getProfitLossReport(
            LocalDate startDate,
            LocalDate endDate,
            Long outletId,
            Long warehouseId) {

        checkPermission();

        // ── 1. SALES (filtered by date + outlet) ────────────────────────────────
        List<Sale> sales = saleRepository.findSaleReportByFilters(
                startDate, endDate, outletId, null, null, null, null, null);

        // Gross Revenue = sum of line-item price × quantity
        BigDecimal grossRevenue = sales.stream()
                .flatMap(s -> s.getSaleItem().stream())
                .map(item -> item.getPrice() != null
                        ? item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int totalSalesCount = sales.size();
        double averageSaleValue = totalSalesCount > 0
                ? grossRevenue.doubleValue() / totalSalesCount : 0.0;

        // ── 2. SALE RETURNS (filtered by same outlet + date range) ──────────────
        BigDecimal totalSaleReturns = saleReturnRepository
                .getTotalReturnAmountByFilters(startDate, endDate, outletId);
        if (totalSaleReturns == null) totalSaleReturns = BigDecimal.ZERO;

        long totalSaleReturnsCount = saleReturnRepository
                .countReturnsByFilters(startDate, endDate, outletId);

        // Net Revenue = Gross Revenue − Sale Returns
        BigDecimal netRevenue = grossRevenue.subtract(totalSaleReturns);

        // ── 3. COGS (cost of goods sold from sale snapshots) ────────────────────
        // Use costPriceAtSale (snapshot recorded at time of sale) or fall back to
        // current product cost price. This is the most accurate COGS measure.
        BigDecimal grossCogs = sales.stream()
                .flatMap(s -> s.getSaleItem().stream())
                .map(item -> {
                    BigDecimal cost = item.getCostPriceAtSale() != null
                            ? item.getCostPriceAtSale()
                            : (item.getProduct() != null && item.getProduct().getCostPrice() != null
                            ? item.getProduct().getCostPrice()
                            : BigDecimal.ZERO);
                    return cost.multiply(BigDecimal.valueOf(item.getQuantity()));
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Purchase Returns reduce the effective purchase cost (COGS adjustment)
        BigDecimal purchaseReturnValue = purchaseReturnRepository
                .getTotalPurchaseReturnAmountByFilters(startDate, endDate, warehouseId);
        if (purchaseReturnValue == null) purchaseReturnValue = BigDecimal.ZERO;

        // Net COGS = gross COGS − purchase returns (restocked goods cost recovered)
        BigDecimal totalCogs = grossCogs.subtract(purchaseReturnValue);
        if (totalCogs.compareTo(BigDecimal.ZERO) < 0) totalCogs = BigDecimal.ZERO;

        // Purchase count is informational (not used in P&L formula directly)
        List<Purchase> purchases = purchaseRepository.findPurchaseReportByFilters(
                startDate, endDate, warehouseId, null, null, null, null, null);
        int totalPurchasesCount = purchases.size();
        BigDecimal totalPurchasesCost = purchases.stream()
                .flatMap(p -> p.getPurchaseItem().stream())
                .map(item -> item.getPrice() != null
                        ? item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        double averagePurchaseValue = totalPurchasesCount > 0
                ? totalPurchasesCost.doubleValue() / totalPurchasesCount : 0.0;

        // ── 4. GROSS PROFIT ──────────────────────────────────────────────────────
        double netRevVal  = netRevenue.doubleValue();
        double cogsVal    = totalCogs.doubleValue();
        double grossProfit = netRevVal - cogsVal;
        double grossProfitMargin = netRevVal > 0 ? (grossProfit / netRevVal) * 100 : 0;

        // Expenses – ALL categories (P&L must show total, not a filtered subset)
        List<Expense> expenses = expenseRepository.findExpenseReportByFilters(
                startDate, endDate, outletId, warehouseId, null,
                null, null, null, null);
        double totalExpenses = expenses.stream()
                .map(Expense::getAmount)
                .filter(a -> a != null)
                .map(BigDecimal::doubleValue)
                .mapToDouble(Double::doubleValue).sum();
        int totalExpensesCount = expenses.size();
        double averageExpense = totalExpensesCount > 0 ? totalExpenses / totalExpensesCount : 0;

        // ── 6. OPERATING PROFIT ──────────────────────────────────────────────────
        double operatingProfit = grossProfit - totalExpenses;
        double operatingProfitMargin = netRevVal > 0 ? (operatingProfit / netRevVal) * 100 : 0;

        // ── 7. NET PROFIT (trading P&L) ──────────────────────────────────────────
        // Net Profit = Operating Profit.
        // Deposits are NOT part of the trading P&L — they are financing/capital items.
        double netProfit = operatingProfit;
        double netProfitMargin = netRevVal > 0 ? (netProfit / netRevVal) * 100 : 0;

        // ── 8. DEPOSITS (Other Income – ALL categories, shown for info only) ────
        List<Deposit> deposits = depositRepository.findDepositReportByFilters(
                startDate, endDate, outletId, null);
        double totalDeposits = deposits.stream()
                .map(Deposit::getAmount)
                .filter(a -> a != null)
                .map(BigDecimal::doubleValue)
                .mapToDouble(Double::doubleValue).sum();
        int totalDepositsCount = deposits.size();
        double averageDeposit = totalDepositsCount > 0 ? totalDeposits / totalDepositsCount : 0;

        // ── 9. BREAKDOWNS ────────────────────────────────────────────────────────
        List<ProfitLossExpenseCategoryDto> expenseBreakdown = buildExpenseBreakdown(expenses);
        List<ProfitLossDepositCategoryDto> depositBreakdown = buildDepositBreakdown(deposits);

        // ── 10. ASSEMBLE DTO ─────────────────────────────────────────────────────
        ProfitLossReportDto dto = new ProfitLossReportDto();
        dto.setStartDate(startDate);
        dto.setEndDate(endDate);

        // Revenue
        dto.setGrossRevenue(grossRevenue.doubleValue());
        dto.setTotalSalesCount(totalSalesCount);
        dto.setAverageSaleValue(averageSaleValue);

        // Sale Returns
        dto.setTotalSaleReturns(totalSaleReturns.doubleValue());
        dto.setTotalSaleReturnsCount((int) totalSaleReturnsCount);

        // Net Revenue
        dto.setTotalRevenue(netRevVal);

        // COGS
        dto.setTotalCogs(cogsVal);
        dto.setTotalPurchasesCount(totalPurchasesCount);
        dto.setTotalPurchaseReturns(purchaseReturnValue.doubleValue());
        dto.setAveragePurchaseValue(averagePurchaseValue);

        // Gross Profit
        dto.setGrossProfit(round(grossProfit));
        dto.setGrossProfitMargin(round(grossProfitMargin));

        // Expenses
        dto.setTotalExpenses(totalExpenses);
        dto.setTotalExpensesCount(totalExpensesCount);
        dto.setAverageExpense(averageExpense);

        // Operating Profit
        dto.setOperatingProfit(round(operatingProfit));
        dto.setOperatingProfitMargin(round(operatingProfitMargin));

        // Deposits (Other Income – informational)
        dto.setTotalDeposits(totalDeposits);
        dto.setTotalDepositsCount(totalDepositsCount);
        dto.setAverageDeposit(averageDeposit);

        // Net Profit
        dto.setNetProfit(round(netProfit));
        dto.setNetProfitMargin(round(netProfitMargin));

        // Breakdowns
        dto.setExpenseBreakdown(expenseBreakdown);
        dto.setDepositBreakdown(depositBreakdown);

        return dto;
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    private List<ProfitLossExpenseCategoryDto> buildExpenseBreakdown(List<Expense> expenses) {
        Map<Long, ProfitLossExpenseCategoryDto> map = new LinkedHashMap<>();
        for (Expense expense : expenses) {
            if (expense.getCategory() != null) {
                Long catId = expense.getCategory().getId();
                ProfitLossExpenseCategoryDto entry = map.computeIfAbsent(catId, id -> {
                    ProfitLossExpenseCategoryDto d = new ProfitLossExpenseCategoryDto();
                    d.setCategoryId(catId);
                    d.setCategoryName(expense.getCategory().getName());
                    d.setTotalAmount(BigDecimal.ZERO);
                    d.setCount(0);
                    return d;
                });
                entry.setTotalAmount(entry.getTotalAmount()
                        .add(expense.getAmount() != null ? expense.getAmount() : BigDecimal.ZERO));
                entry.setCount(entry.getCount() + 1);
            }
        }
        return new ArrayList<>(map.values());
    }

    private List<ProfitLossDepositCategoryDto> buildDepositBreakdown(List<Deposit> deposits) {
        Map<Long, ProfitLossDepositCategoryDto> map = new LinkedHashMap<>();
        for (Deposit deposit : deposits) {
            if (deposit.getCategory() != null) {
                Long catId = deposit.getCategory().getId();
                ProfitLossDepositCategoryDto entry = map.computeIfAbsent(catId, id -> {
                    ProfitLossDepositCategoryDto d = new ProfitLossDepositCategoryDto();
                    d.setCategoryId(catId);
                    d.setCategoryName(deposit.getCategory().getName());
                    d.setTotalAmount(BigDecimal.ZERO);
                    d.setCount(0);
                    return d;
                });
                entry.setTotalAmount(entry.getTotalAmount()
                        .add(deposit.getAmount() != null ? deposit.getAmount() : BigDecimal.ZERO));
                entry.setCount(entry.getCount() + 1);
            }
        }
        return new ArrayList<>(map.values());
    }
}