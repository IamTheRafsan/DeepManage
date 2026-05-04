package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.ProfitLossDepositCategoryDto;
import com.digitalrangersbd.DeepManage.Dto.ProfitLossExpenseCategoryDto;
import com.digitalrangersbd.DeepManage.Dto.ProfitLossReportDto;
import com.digitalrangersbd.DeepManage.Entity.Deposit;
import com.digitalrangersbd.DeepManage.Entity.Expense;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.DepositRepository;
import com.digitalrangersbd.DeepManage.Repository.ExpenseRepository;
import com.digitalrangersbd.DeepManage.Repository.PurchaseRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

@Service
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

    // ---- Permission check
    private void checkPermission() {
        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewProfitLossReportPermission(userId)) {
            throw new SecurityException("User does not have permission to view profit & loss reports.");
        }
    }

    // ========== Overall P&L (all-time) ==========
    public ProfitLossReportDto getOverallProfitLoss() {
        checkPermission();

        // Revenue
        double totalRevenue = safe(saleRepository.getTotalRevenue());
        long salesCount = saleRepository.findByDeletedFalse().size();

        // COGS
        double totalCogs = safe(purchaseRepository.getTotalCost());
        long purchasesCount = purchaseRepository.findByDeletedFalse().size();

        // Expenses
        double totalExpenses = safe(expenseRepository.getTotalExpenseAmount());
        List<Expense> allExpenses = expenseRepository.findByDeletedFalse();
        long expensesCount = allExpenses.size();

        // Deposits
        double totalDeposits = safe(depositRepository.getTotalDepositAmount());
        List<Deposit> allDeposits = depositRepository.findByDeletedFalse();
        long depositsCount = allDeposits.size();

        // Build breakdowns
        List<ProfitLossExpenseCategoryDto> expenseBreakdown = buildExpenseBreakdown(allExpenses);
        List<ProfitLossDepositCategoryDto> depositBreakdown = buildDepositBreakdown(allDeposits);

        return buildDto(null, null,
                totalRevenue, salesCount,
                totalCogs, purchasesCount,
                totalExpenses, expensesCount,
                totalDeposits, depositsCount,
                expenseBreakdown, depositBreakdown);
    }

    // ========== P&L by date range ==========
    public ProfitLossReportDto getProfitLossByDateRange(LocalDate startDate, LocalDate endDate) {
        checkPermission();

        // Revenue
        double totalRevenue = safe(saleRepository.getTotalRevenueByDateRange(startDate, endDate));
        long salesCount = saleRepository.countByDeletedFalseAndSaleDateBetween(startDate, endDate);

        // COGS
        double totalCogs = safe(purchaseRepository.getTotalCostByDateRange(startDate, endDate));
        long purchasesCount = purchaseRepository.countByDeletedFalseAndPurchaseDateBetween(startDate, endDate);

        // Expenses
        double totalExpenses = safe(expenseRepository.getTotalExpenseAmountByDateRange(startDate, endDate));
        List<Expense> expenses = expenseRepository.findActiveExpensesByDateRange(startDate, endDate);
        long expensesCount = expenseRepository.countActiveExpensesByDateRange(startDate, endDate);

        // Deposits
        double totalDeposits = safe(depositRepository.getTotalDepositAmountByDateRange(startDate, endDate));
        long depositsCount = depositRepository.countActiveDepositsByDateRange(startDate, endDate);

        // Build breakdowns from fetched expenses
        List<ProfitLossExpenseCategoryDto> expenseBreakdown = buildExpenseBreakdown(expenses);
        // For deposits, we need to fetch the list for breakdown
        List<Deposit> deposits = depositRepository.findByDeletedFalse().stream()
                .filter(d -> d.getCreated_date() != null
                        && !d.getCreated_date().isBefore(startDate)
                        && !d.getCreated_date().isAfter(endDate))
                .toList();
        List<ProfitLossDepositCategoryDto> depositBreakdown = buildDepositBreakdown(deposits);

        return buildDto(startDate, endDate,
                totalRevenue, salesCount,
                totalCogs, purchasesCount,
                totalExpenses, expensesCount,
                totalDeposits, depositsCount,
                expenseBreakdown, depositBreakdown);
    }

    // ========== P&L by outlet ==========
    public ProfitLossReportDto getProfitLossByOutlet(Long outletId) {
        checkPermission();

        // Revenue
        double totalRevenue = safe(saleRepository.getTotalRevenueByOutlet(outletId));
        long salesCount = saleRepository.countByDeletedFalseAndOutletId(outletId);

        // COGS — Purchases don't have outlet, so we use all-time total
        double totalCogs = safe(purchaseRepository.getTotalCost());
        long purchasesCount = purchaseRepository.findByDeletedFalse().size();

        // Expenses
        double totalExpenses = safe(expenseRepository.getTotalExpenseAmountByOutlet(outletId));
        List<Expense> expenses = expenseRepository.findByDeletedFalseAndOutletId(outletId);
        long expensesCount = expenses.size();

        // Deposits
        double totalDeposits = safe(depositRepository.getTotalDepositAmountByOutlet(outletId));
        long depositsCount = depositRepository.countByDeletedFalseAndOutletId(outletId);

        // Breakdowns
        List<ProfitLossExpenseCategoryDto> expenseBreakdown = buildExpenseBreakdown(expenses);
        List<Deposit> deposits = depositRepository.findByDeletedFalse().stream()
                .filter(d -> d.getOutlet() != null && d.getOutlet().getId().equals(outletId))
                .toList();
        List<ProfitLossDepositCategoryDto> depositBreakdown = buildDepositBreakdown(deposits);

        return buildDto(null, null,
                totalRevenue, salesCount,
                totalCogs, purchasesCount,
                totalExpenses, expensesCount,
                totalDeposits, depositsCount,
                expenseBreakdown, depositBreakdown);
    }

    // ========== P&L by date range + outlet ==========
    public ProfitLossReportDto getProfitLossByDateRangeAndOutlet(
            LocalDate startDate, LocalDate endDate, Long outletId) {
        checkPermission();

        // Revenue
        double totalRevenue = safe(saleRepository.getTotalRevenueByDateRangeAndOutlet(startDate, endDate, outletId));
        long salesCount = saleRepository.countByDeletedFalseAndSaleDateBetweenAndOutletId(startDate, endDate, outletId);

        // COGS — Purchases don't have outlet, use date range only
        double totalCogs = safe(purchaseRepository.getTotalCostByDateRange(startDate, endDate));
        long purchasesCount = purchaseRepository.countByDeletedFalseAndPurchaseDateBetween(startDate, endDate);

        // Expenses
        double totalExpenses = safe(expenseRepository.getTotalExpenseAmountByDateRangeAndOutlet(startDate, endDate, outletId));
        long expensesCount = expenseRepository.countActiveExpensesByDateRangeAndOutlet(startDate, endDate, outletId);

        // Deposits
        double totalDeposits = safe(depositRepository.getTotalDepositAmountByDateRangeAndOutlet(startDate, endDate, outletId));
        long depositsCount = depositRepository.countActiveDepositsByDateRangeAndOutlet(startDate, endDate, outletId);

        // Breakdowns
        List<Expense> expenses = expenseRepository.findActiveExpensesByDateRangeAndOutlet(startDate, endDate, outletId);
        List<ProfitLossExpenseCategoryDto> expenseBreakdown = buildExpenseBreakdown(expenses);
        List<Deposit> deposits = depositRepository.findByDeletedFalse().stream()
                .filter(d -> d.getOutlet() != null && d.getOutlet().getId().equals(outletId))
                .filter(d -> d.getCreated_date() != null
                        && !d.getCreated_date().isBefore(startDate)
                        && !d.getCreated_date().isAfter(endDate))
                .toList();
        List<ProfitLossDepositCategoryDto> depositBreakdown = buildDepositBreakdown(deposits);

        return buildDto(startDate, endDate,
                totalRevenue, salesCount,
                totalCogs, purchasesCount,
                totalExpenses, expensesCount,
                totalDeposits, depositsCount,
                expenseBreakdown, depositBreakdown);
    }

    // ========== Helper: Build the DTO ==========
    private ProfitLossReportDto buildDto(
            LocalDate startDate, LocalDate endDate,
            double totalRevenue, long salesCount,
            double totalCogs, long purchasesCount,
            double totalExpenses, long expensesCount,
            double totalDeposits, long depositsCount,
            List<ProfitLossExpenseCategoryDto> expenseBreakdown,
            List<ProfitLossDepositCategoryDto> depositBreakdown) {

        ProfitLossReportDto dto = new ProfitLossReportDto();

        dto.setStartDate(startDate);
        dto.setEndDate(endDate);

        // Revenue
        dto.setTotalRevenue(totalRevenue);
        dto.setTotalSalesCount(salesCount);

        // COGS
        dto.setTotalCogs(totalCogs);
        dto.setTotalPurchasesCount(purchasesCount);

        // Gross Profit
        double grossProfit = totalRevenue - totalCogs;
        dto.setGrossProfit(grossProfit);
        dto.setGrossProfitMargin(totalRevenue != 0
                ? Math.round((grossProfit / totalRevenue) * 10000.0) / 100.0
                : 0.0);

        // Expenses
        dto.setTotalExpenses(totalExpenses);
        dto.setTotalExpensesCount(expensesCount);

        // Deposits (Other Income)
        dto.setTotalDeposits(totalDeposits);
        dto.setTotalDepositsCount(depositsCount);

        // Net Profit
        double netProfit = grossProfit - totalExpenses + totalDeposits;
        dto.setNetProfit(netProfit);
        dto.setNetProfitMargin(totalRevenue != 0
                ? Math.round((netProfit / totalRevenue) * 10000.0) / 100.0
                : 0.0);

        // Breakdowns
        dto.setExpenseBreakdown(expenseBreakdown);
        dto.setDepositBreakdown(depositBreakdown);

        return dto;
    }

    // ========== Helper: Build expense category breakdown ==========
    private List<ProfitLossExpenseCategoryDto> buildExpenseBreakdown(List<Expense> expenses) {

        Map<Long, ProfitLossExpenseCategoryDto> map = new LinkedHashMap<>();

        for (Expense expense : expenses) {
            if (expense.getCategory() != null) {
                Long catId = expense.getCategory().getId();
                ProfitLossExpenseCategoryDto entry = map.computeIfAbsent(catId, id -> {
                    ProfitLossExpenseCategoryDto dto = new ProfitLossExpenseCategoryDto();
                    dto.setCategoryId(catId);
                    dto.setCategoryName(expense.getCategory().getName());
                    dto.setTotalAmount(0);
                    dto.setCount(0);
                    return dto;
                });
                entry.setTotalAmount(entry.getTotalAmount() + (expense.getAmount() != null ? expense.getAmount() : 0));
                entry.setCount(entry.getCount() + 1);
            }
        }

        return new ArrayList<>(map.values());
    }

    // ========== Helper: Build deposit category breakdown ==========
    private List<ProfitLossDepositCategoryDto> buildDepositBreakdown(List<Deposit> deposits) {

        Map<Long, ProfitLossDepositCategoryDto> map = new LinkedHashMap<>();

        for (Deposit deposit : deposits) {
            if (deposit.getCategory() != null) {
                Long catId = deposit.getCategory().getId();
                ProfitLossDepositCategoryDto entry = map.computeIfAbsent(catId, id -> {
                    ProfitLossDepositCategoryDto dto = new ProfitLossDepositCategoryDto();
                    dto.setCategoryId(catId);
                    dto.setCategoryName(deposit.getCategory().getName());
                    dto.setTotalAmount(0);
                    dto.setCount(0);
                    return dto;
                });
                entry.setTotalAmount(entry.getTotalAmount() + (deposit.getAmount() != null ? deposit.getAmount() : 0));
                entry.setCount(entry.getCount() + 1);
            }
        }

        return new ArrayList<>(map.values());
    }

    // ========== Null-safe helper ==========
    private double safe(Double value) {
        return value != null ? value : 0.0;
    }

}
