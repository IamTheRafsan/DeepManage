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

@Service
@Transactional
public class ProfitLossReportService {

    private final SaleRepository saleRepository;
    private final PurchaseRepository purchaseRepository;
    private final ExpenseRepository expenseRepository;
    private final DepositRepository depositRepository;
    private final RoleAuthorization roleAuthorization;

    public ProfitLossReportService(SaleRepository saleRepository,
                                   PurchaseRepository purchaseRepository,
                                   ExpenseRepository expenseRepository,
                                   DepositRepository depositRepository,
                                   RoleAuthorization roleAuthorization) {
        this.saleRepository = saleRepository;
        this.purchaseRepository = purchaseRepository;
        this.expenseRepository = expenseRepository;
        this.depositRepository = depositRepository;
        this.roleAuthorization = roleAuthorization;
    }

    private void checkPermission() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewProfitLossReportPermission(userId)) {
            throw new SecurityException("User does not have permission to view profit & loss reports.");
        }
    }

    // Single API with all filters (like your other reports)
    public ProfitLossReportDto getProfitLossReport(
            LocalDate startDate,
            LocalDate endDate,
            Long outletId,
            Long warehouseId,
            Long expenseCategoryId,
            Long depositCategoryId) {

        checkPermission();

        // 1. Sales/Revenue with filters
        List<Sale> sales = getFilteredSales(startDate, endDate, outletId);
        BigDecimal totalRevenue = sales.stream()
                .map(sale -> sale.getSaleItem().stream()
                        .map(item -> item.getPrice() != null ? item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())) : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        // COGS accurately derived from costPriceAtSale snapshot or product costPrice
        BigDecimal totalCogs = sales.stream()
                .map(sale -> sale.getSaleItem().stream()
                        .map(item -> {
                            BigDecimal cost = item.getCostPriceAtSale() != null ? item.getCostPriceAtSale()
                                    : (item.getProduct() != null && item.getProduct().getCostPrice() != null ? item.getProduct().getCostPrice() : BigDecimal.ZERO);
                            return cost.multiply(BigDecimal.valueOf(item.getQuantity()));
                        })
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        int totalSalesCount = sales.size();
        double averageSaleValue = totalSalesCount > 0 ? totalRevenue.doubleValue() / totalSalesCount : 0;

        // 2. Purchases with filters (for purchase stats)
        List<Purchase> purchases = getFilteredPurchases(startDate, endDate, warehouseId);
        BigDecimal totalPurchasesCost = purchases.stream()
                .map(purchase -> purchase.getPurchaseItem().stream()
                        .map(item -> item.getPrice() != null ? item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())) : BigDecimal.ZERO)
                        .reduce(BigDecimal.ZERO, BigDecimal::add))
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        int totalPurchasesCount = purchases.size();
        double averagePurchaseValue = totalPurchasesCount > 0 ? totalPurchasesCost.doubleValue() / totalPurchasesCount : 0;

        // 3. Expenses with filters
        List<Expense> expenses = getFilteredExpenses(startDate, endDate, outletId, warehouseId, expenseCategoryId);
        double totalExpenses = expenses.stream().map(Expense::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).doubleValue();
        int totalExpensesCount = expenses.size();
        double averageExpense = totalExpensesCount > 0 ? totalExpenses / totalExpensesCount : 0;

        // 4. Deposits with filters
        List<Deposit> deposits = getFilteredDeposits(startDate, endDate, outletId, depositCategoryId);
        double totalDeposits = deposits.stream().map(Deposit::getAmount).reduce(BigDecimal.ZERO, BigDecimal::add).doubleValue();
        int totalDepositsCount = deposits.size();
        double averageDeposit = totalDepositsCount > 0 ? totalDeposits / totalDepositsCount : 0;

        // 5. Calculate profits using double values
        double revVal = totalRevenue.doubleValue();
        double cogsVal = totalCogs.doubleValue();
        double grossProfit = revVal - cogsVal;
        double grossProfitMargin = revVal > 0 ? (grossProfit / revVal) * 100 : 0;

        double operatingProfit = grossProfit - totalExpenses;
        double operatingProfitMargin = revVal > 0 ? (operatingProfit / revVal) * 100 : 0;

        double netProfit = operatingProfit + totalDeposits;
        double netProfitMargin = revVal > 0 ? (netProfit / revVal) * 100 : 0;

        // 6. Build breakdowns
        List<ProfitLossExpenseCategoryDto> expenseBreakdown = buildExpenseBreakdown(expenses);
        List<ProfitLossDepositCategoryDto> depositBreakdown = buildDepositBreakdown(deposits);

        // 7. Build and return DTO
        ProfitLossReportDto dto = new ProfitLossReportDto();
        dto.setStartDate(startDate);
        dto.setEndDate(endDate);
        dto.setTotalRevenue(revVal);
        dto.setTotalSalesCount(totalSalesCount);
        dto.setAverageSaleValue(averageSaleValue);
        dto.setTotalCogs(cogsVal);
        dto.setTotalPurchasesCount(totalPurchasesCount);
        dto.setAveragePurchaseValue(averagePurchaseValue);
        dto.setGrossProfit(grossProfit);
        dto.setGrossProfitMargin(Math.round(grossProfitMargin * 100) / 100.0);
        dto.setTotalExpenses(totalExpenses);
        dto.setTotalExpensesCount(totalExpensesCount);
        dto.setAverageExpense(averageExpense);
        dto.setOperatingProfit(operatingProfit);
        dto.setOperatingProfitMargin(Math.round(operatingProfitMargin * 100) / 100.0);
        dto.setTotalDeposits(totalDeposits);
        dto.setTotalDepositsCount(totalDepositsCount);
        dto.setAverageDeposit(averageDeposit);
        dto.setNetProfit(netProfit);
        dto.setNetProfitMargin(Math.round(netProfitMargin * 100) / 100.0);
        dto.setExpenseBreakdown(expenseBreakdown);
        dto.setDepositBreakdown(depositBreakdown);

        return dto;
    }

    // Helper methods for filtering
    private List<Sale> getFilteredSales(LocalDate startDate, LocalDate endDate, Long outletId) {
        return saleRepository.findSaleReportByFilters(startDate, endDate, outletId, null, null, null, null, null);
    }

    private List<Purchase> getFilteredPurchases(LocalDate startDate, LocalDate endDate, Long warehouseId) {
        return purchaseRepository.findPurchaseReportByFilters(startDate, endDate, warehouseId, null, null, null, null, null);
    }

    private List<Expense> getFilteredExpenses(LocalDate startDate, LocalDate endDate, Long outletId, Long warehouseId, Long categoryId) {
        return expenseRepository.findExpenseReportByFilters(startDate, endDate, outletId, warehouseId, categoryId, null, null, null, null);
    }

    private List<Deposit> getFilteredDeposits(LocalDate startDate, LocalDate endDate, Long outletId, Long categoryId) {
        // You'll need to add this method to DepositRepository
        return depositRepository.findDepositReportByFilters(startDate, endDate, outletId, categoryId);
    }

    private List<ProfitLossExpenseCategoryDto> buildExpenseBreakdown(List<Expense> expenses) {
        Map<Long, ProfitLossExpenseCategoryDto> map = new LinkedHashMap<>();
        for (Expense expense : expenses) {
            if (expense.getCategory() != null) {
                Long catId = expense.getCategory().getId();
                ProfitLossExpenseCategoryDto entry = map.computeIfAbsent(catId, id -> {
                    ProfitLossExpenseCategoryDto dto = new ProfitLossExpenseCategoryDto();
                    dto.setCategoryId(catId);
                    dto.setCategoryName(expense.getCategory().getName());
                    dto.setTotalAmount(BigDecimal.ZERO);
                    dto.setCount(0);
                    return dto;
                });
                entry.setTotalAmount(entry.getTotalAmount().add(expense.getAmount() != null ? expense.getAmount() : BigDecimal.ZERO));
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
                    ProfitLossDepositCategoryDto dto = new ProfitLossDepositCategoryDto();
                    dto.setCategoryId(catId);
                    dto.setCategoryName(deposit.getCategory().getName());
                    dto.setTotalAmount(BigDecimal.ZERO);
                    dto.setCount(0);
                    return dto;
                });
                entry.setTotalAmount(entry.getTotalAmount().add(deposit.getAmount() != null ? deposit.getAmount() : BigDecimal.ZERO));
                entry.setCount(entry.getCount() + 1);
            }
        }
        return new ArrayList<>(map.values());
    }
}