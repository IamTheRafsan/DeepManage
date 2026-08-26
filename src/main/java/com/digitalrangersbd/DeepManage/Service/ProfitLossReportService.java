package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.*;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.*;
import java.util.stream.Stream;

/**
 * Profit & Loss Report Service
 *
 * Industry-standard P&L formula:
 *
 *   Gross Revenue       = sum(saleItem.price × saleItem.quantity)  [for matching sales]
 *   Sale Returns        = sum(returnItem.price × returnItem.quantity) [for matching returns]
 *   Net Revenue         = Gross Revenue - Sale Returns
 *
 *   COGS                = sum(costPriceAtSale × qty sold)
 *                       (cost of goods actually sold; costPriceAtSale is the cost
 *                        snapshot recorded at time of sale. Purchase returns are NOT
 *                        deducted here — they adjust inventory / purchases, not the
 *                        cost of the goods that were sold.)
 *
 *   Gross Profit        = Net Revenue - COGS
 *   Gross Profit Margin = Gross Profit / Net Revenue × 100
 *
 *   Operating Expenses  = Expenses in period (filtered by outlet/warehouse)
 *   Operating Profit    = Gross Profit - Operating Expenses
 *   Operating Margin    = Operating Profit / Net Revenue × 100
 *
 *   Net Profit          = Operating Profit   ← standard trading P&L (no deposit/financing items)
 *   Net Profit Margin   = Net Profit / Net Revenue × 100
 *
 *   Other Income        = Deposits shown separately for informational purposes
 *                         (capital injections / loans are financing flows, NOT trading income)
 *
 * All monetary aggregation is done in BigDecimal; values are converted to double
 * (rounded to 2 decimal places) only at the DTO boundary.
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
                .flatMap(s -> safeStream(s.getSaleItem()))
                .map(item -> item.getPrice() != null
                        ? item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int totalSalesCount = sales.size();
        BigDecimal averageSaleValue = totalSalesCount > 0
                ? grossRevenue.divide(BigDecimal.valueOf(totalSalesCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // ── 2. SALE RETURNS (by return date + same outlet) ──────────────────────
        BigDecimal totalSaleReturns = saleReturnRepository
                .getTotalReturnAmountByFilters(startDate, endDate, outletId);
        if (totalSaleReturns == null) totalSaleReturns = BigDecimal.ZERO;

        long totalSaleReturnsCount = saleReturnRepository
                .countReturnsByFilters(startDate, endDate, outletId);

        // Net Revenue = Gross Revenue − Sale Returns
        BigDecimal netRevenue = grossRevenue.subtract(totalSaleReturns);

        // ── 3. COGS = cost of goods actually sold (perpetual / specific cost) ────
        // Uses costPriceAtSale snapshot, falling back to current product cost.
        // Purchase returns are NOT deducted: COGS already reflects only the goods
        // that were sold, so subtracting supplier returns would understate COGS and
        // overstate profit. (Matches SaleRepository.getTotalCogsByDateRange.)
        BigDecimal totalCogs = sales.stream()
                .flatMap(s -> safeStream(s.getSaleItem()))
                .map(item -> {
                    BigDecimal cost = item.getCostPriceAtSale() != null
                            ? item.getCostPriceAtSale()
                            : (item.getProduct() != null && item.getProduct().getCostPrice() != null
                            ? item.getProduct().getCostPrice()
                            : BigDecimal.ZERO);
                    return cost.multiply(BigDecimal.valueOf(item.getQuantity()));
                })
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // Purchases + purchase returns are informational only (NOT part of COGS).
        List<Purchase> purchases = purchaseRepository.findPurchaseReportByFilters(
                startDate, endDate, warehouseId, null, null, null, null, null);
        int totalPurchasesCount = purchases.size();
        BigDecimal totalPurchasesCost = purchases.stream()
                .flatMap(p -> safeStream(p.getPurchaseItem()))
                .map(item -> item.getPrice() != null
                        ? item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()))
                        : BigDecimal.ZERO)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        BigDecimal averagePurchaseValue = totalPurchasesCount > 0
                ? totalPurchasesCost.divide(BigDecimal.valueOf(totalPurchasesCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        BigDecimal purchaseReturnValue = purchaseReturnRepository
                .getTotalPurchaseReturnAmountByFilters(startDate, endDate, warehouseId);
        if (purchaseReturnValue == null) purchaseReturnValue = BigDecimal.ZERO;

        // ── 4. GROSS PROFIT ──────────────────────────────────────────────────────
        BigDecimal grossProfit = netRevenue.subtract(totalCogs);
        double grossProfitMargin = marginPercent(grossProfit, netRevenue);

        // ── 5. OPERATING EXPENSES – ALL categories (P&L shows the total) ─────────
        List<Expense> expenses = expenseRepository.findExpenseReportByFilters(
                startDate, endDate, outletId, warehouseId, null,
                null, null, null, null);
        BigDecimal totalExpenses = expenses.stream()
                .map(Expense::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int totalExpensesCount = expenses.size();
        BigDecimal averageExpense = totalExpensesCount > 0
                ? totalExpenses.divide(BigDecimal.valueOf(totalExpensesCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // ── 6. OPERATING PROFIT ──────────────────────────────────────────────────
        BigDecimal operatingProfit = grossProfit.subtract(totalExpenses);
        double operatingProfitMargin = marginPercent(operatingProfit, netRevenue);

        // ── 7. NET PROFIT (trading P&L) ──────────────────────────────────────────
        // Net Profit = Operating Profit.
        // Deposits are NOT part of the trading P&L — they are financing/capital items.
        BigDecimal netProfit = operatingProfit;
        double netProfitMargin = marginPercent(netProfit, netRevenue);

        // ── 8. DEPOSITS (Other Income – ALL categories, shown for info only) ────
        List<Deposit> deposits = depositRepository.findDepositReportByFilters(
                startDate, endDate, outletId, null);
        BigDecimal totalDeposits = deposits.stream()
                .map(Deposit::getAmount)
                .filter(Objects::nonNull)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int totalDepositsCount = deposits.size();
        BigDecimal averageDeposit = totalDepositsCount > 0
                ? totalDeposits.divide(BigDecimal.valueOf(totalDepositsCount), 2, RoundingMode.HALF_UP)
                : BigDecimal.ZERO;

        // ── 9. BREAKDOWNS ────────────────────────────────────────────────────────
        List<ProfitLossExpenseCategoryDto> expenseBreakdown = buildExpenseBreakdown(expenses);
        List<ProfitLossDepositCategoryDto> depositBreakdown = buildDepositBreakdown(deposits);

        // ── 10. ASSEMBLE DTO (money rounded to 2dp for a clean statement) ────────
        ProfitLossReportDto dto = new ProfitLossReportDto();
        dto.setStartDate(startDate);
        dto.setEndDate(endDate);

        // Revenue
        dto.setGrossRevenue(money(grossRevenue));
        dto.setTotalSalesCount(totalSalesCount);
        dto.setAverageSaleValue(money(averageSaleValue));

        // Sale Returns
        dto.setTotalSaleReturns(money(totalSaleReturns));
        dto.setTotalSaleReturnsCount((int) totalSaleReturnsCount);

        // Net Revenue
        dto.setTotalRevenue(money(netRevenue));

        // COGS
        dto.setTotalCogs(money(totalCogs));
        dto.setTotalPurchasesCount(totalPurchasesCount);
        dto.setTotalPurchaseReturns(money(purchaseReturnValue));   // informational only
        dto.setAveragePurchaseValue(money(averagePurchaseValue));

        // Gross Profit
        dto.setGrossProfit(money(grossProfit));
        dto.setGrossProfitMargin(round(grossProfitMargin));

        // Expenses
        dto.setTotalExpenses(money(totalExpenses));
        dto.setTotalExpensesCount(totalExpensesCount);
        dto.setAverageExpense(money(averageExpense));

        // Operating Profit
        dto.setOperatingProfit(money(operatingProfit));
        dto.setOperatingProfitMargin(round(operatingProfitMargin));

        // Deposits (Other Income – informational)
        dto.setTotalDeposits(money(totalDeposits));
        dto.setTotalDepositsCount(totalDepositsCount);
        dto.setAverageDeposit(money(averageDeposit));

        // Net Profit
        dto.setNetProfit(money(netProfit));
        dto.setNetProfitMargin(round(netProfitMargin));

        // Breakdowns
        dto.setExpenseBreakdown(expenseBreakdown);
        dto.setDepositBreakdown(depositBreakdown);

        return dto;
    }

    // ─── Helpers ────────────────────────────────────────────────────────────────

    /** Rounds a raw double (e.g. a margin percentage) to 2 decimal places. */
    private double round(double value) {
        return Math.round(value * 100.0) / 100.0;
    }

    /** Converts a monetary BigDecimal to a 2dp double for the DTO. */
    private double money(BigDecimal value) {
        return value == null
                ? 0.0
                : value.setScale(2, RoundingMode.HALF_UP).doubleValue();
    }

    /** Margin % = value / base × 100, guarded for a non-positive base. */
    private double marginPercent(BigDecimal value, BigDecimal base) {
        if (base == null || base.signum() <= 0) return 0.0;
        return round(value.divide(base, 6, RoundingMode.HALF_UP).doubleValue() * 100);
    }

    /** Null-safe stream over a possibly-null collection. */
    private static <T> Stream<T> safeStream(Collection<T> collection) {
        return collection == null ? Stream.empty() : collection.stream();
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
