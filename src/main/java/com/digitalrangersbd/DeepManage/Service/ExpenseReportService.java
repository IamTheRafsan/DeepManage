package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.ExpenseReportDto;
import com.digitalrangersbd.DeepManage.Entity.Expense;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.ExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@Transactional
public class ExpenseReportService {

    private final ExpenseRepository expenseRepository;
    private final RoleAuthorization roleAuthorization;

    public ExpenseReportService(ExpenseRepository expenseRepository, RoleAuthorization roleAuthorization) {
        this.expenseRepository = expenseRepository;
        this.roleAuthorization = roleAuthorization;
    }

    // ---- Permission check
    private void checkPermission() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewExpenseReportPermission(userId)) {
            throw new SecurityException("User does not have permission to view expense reports.");
        }
    }

    public ExpenseReportDto getExpenseReportByFilters(
            LocalDate startDate,
            LocalDate endDate,
            Long outletId,
            Long warehouseId,
            Long categoryId,
            Long paymentTypeId,
            String paymentStatus,
            String userId,
            String reference
    ) {
        checkPermission();

        // Convert paymentStatus string to Enum if provided
        PaymentStatus status = null;
        if (paymentStatus != null && !paymentStatus.isEmpty()) {
            try {
                status = PaymentStatus.valueOf(paymentStatus.toUpperCase());
            } catch (IllegalArgumentException e) {
                throw new RuntimeException("Invalid payment status: " + paymentStatus);
            }
        }

        List<Expense> expenses = expenseRepository.findExpenseReportByFilters(
                startDate, endDate, outletId, warehouseId, categoryId,
                paymentTypeId, status, userId, reference
        );

        return buildReport(expenses);
    }


    // ---- Build report from expense list
    private ExpenseReportDto buildReport(List<Expense> expenses) {
        ExpenseReportDto report = new ExpenseReportDto();
        report.setTotalExpenses(expenses.size());
        report.setExpenses(expenses);

        if (expenses.isEmpty()) {
            report.setTotalAmount(BigDecimal.ZERO);
            report.setAverageExpense(0);
            report.setHighestExpense(0);
            report.setLowestExpense(0);
            report.setPaidAmount(BigDecimal.ZERO);
            report.setUnpaidAmount(0);
            report.setDueAmount(BigDecimal.ZERO);
            return report;
        }

        BigDecimal totalAmount = BigDecimal.ZERO;
        BigDecimal paidAmount = BigDecimal.ZERO;
        BigDecimal unpaidAmount = BigDecimal.ZERO;
        BigDecimal dueAmount = BigDecimal.ZERO;
        BigDecimal highestExpense = BigDecimal.valueOf(Double.MIN_VALUE);
        BigDecimal lowestExpense = BigDecimal.valueOf(Double.MAX_VALUE);

        for (Expense expense : expenses) {
            if (expense.getAmount() != null) {
                BigDecimal amount = expense.getAmount();
                totalAmount = totalAmount.add(amount);

                // Track highest and lowest
                if (amount.compareTo(highestExpense) > 0) {
                    highestExpense = amount;
                }
                if (amount.compareTo(lowestExpense) < 0) {
                    lowestExpense = amount;
                }

                // Breakdown by status
                if (expense.getStatus() != null) {
                    switch (expense.getStatus()) {
                        case PAID:
                            paidAmount = paidAmount.add(amount);
                            break;
                        case UNPAID:
                            unpaidAmount = unpaidAmount.add(amount);
                            break;
                        case DUE:
                            dueAmount = dueAmount.add(amount);
                            break;
                    }
                }
            }
        }

        // Set calculated values
        report.setTotalAmount(totalAmount);
        report.setPaidAmount(paidAmount);
        report.setUnpaidAmount(unpaidAmount.doubleValue());
        report.setDueAmount(dueAmount);
        report.setHighestExpense(highestExpense.doubleValue());
        report.setLowestExpense(lowestExpense.doubleValue());
        report.setAverageExpense(totalAmount.divide(BigDecimal.valueOf(expenses.size()), 2, java.math.RoundingMode.HALF_UP).doubleValue());

        return report;
    }

    // All expenses
    public ExpenseReportDto getAllExpensesReport() {
        checkPermission();
        List<Expense> expenses = expenseRepository.findByDeletedFalse();
        return buildReport(expenses);
    }

    // By date range
    public ExpenseReportDto getExpensesByDateRange(LocalDate startDate, LocalDate endDate) {
        checkPermission();
        return buildReport(expenseRepository.findActiveExpensesByDateRange(startDate, endDate));
    }

    // By outlet
    public ExpenseReportDto getExpensesByOutlet(Long outletId) {
        checkPermission();
        List<Expense> expenses = expenseRepository.findByDeletedFalseAndOutletId(outletId);
        return buildReport(expenses);
    }

    // By warehouse
    public ExpenseReportDto getExpensesByWarehouse(Long warehouseId) {
        checkPermission();
        List<Expense> expenses = expenseRepository.findByDeletedFalseAndWarehouseId(warehouseId);
        return buildReport(expenses);
    }

    // By expense category
    public ExpenseReportDto getExpensesByCategory(Long categoryId) {
        checkPermission();
        List<Expense> expenses = expenseRepository.findByDeletedFalseAndCategoryId(categoryId);
        return buildReport(expenses);
    }

    // By payment type
    public ExpenseReportDto getExpensesByPaymentType(Long paymentTypeId) {
        checkPermission();
        List<Expense> expenses = expenseRepository.findByDeletedFalseAndPaymentTypeId(paymentTypeId);
        return buildReport(expenses);
    }

    // By payment status
    public ExpenseReportDto getExpensesByStatus(PaymentStatus status) {
        checkPermission();
        List<Expense> expenses = expenseRepository.findByDeletedFalseAndStatus(status);
        return buildReport(expenses);
    }

    // By user
    public ExpenseReportDto getExpensesByUser(String userId) {
        checkPermission();
        List<Expense> expenses = expenseRepository.findActiveExpensesByUser(userId);
        return buildReport(expenses);
    }

    // Date range + outlet
    public ExpenseReportDto getExpensesByDateRangeAndOutlet(LocalDate startDate, LocalDate endDate, Long outletId) {
        checkPermission();
        return buildReport(expenseRepository.findActiveExpensesByDateRangeAndOutlet(startDate, endDate, outletId));
    }

    // Date range + warehouse
    public ExpenseReportDto getExpensesByDateRangeAndWarehouse(LocalDate startDate, LocalDate endDate, Long warehouseId) {
        checkPermission();
        return buildReport(expenseRepository.findActiveExpensesByDateRangeAndWarehouse(startDate, endDate, warehouseId));
    }

    // Date range + category
    public ExpenseReportDto getExpensesByDateRangeAndCategory(LocalDate startDate, LocalDate endDate, Long categoryId) {
        checkPermission();
        return buildReport(expenseRepository.findActiveExpensesByDateRangeAndCategory(startDate, endDate, categoryId));
    }

    // Date range + payment type
    public ExpenseReportDto getExpensesByDateRangeAndPaymentType(LocalDate startDate, LocalDate endDate, Long paymentTypeId) {
        checkPermission();
        return buildReport(expenseRepository.findActiveExpensesByDateRangeAndPaymentType(startDate, endDate, paymentTypeId));
    }

    // Date range + status
    public ExpenseReportDto getExpensesByDateRangeAndStatus(LocalDate startDate, LocalDate endDate, PaymentStatus status) {
        checkPermission();
        return buildReport(expenseRepository.findActiveExpensesByDateRangeAndStatus(startDate, endDate, status));
    }

    // Date range + user
    public ExpenseReportDto getExpensesByDateRangeAndUser(LocalDate startDate, LocalDate endDate, String userId) {
        checkPermission();
        List<Expense> expenses = expenseRepository.findActiveExpensesByDateRangeAndUser(startDate, endDate, userId);
        return buildReport(expenses);
    }

}
