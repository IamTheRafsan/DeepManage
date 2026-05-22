package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.ExpenseReportDto;
import com.digitalrangersbd.DeepManage.Entity.Expense;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.ExpenseRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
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

        double totalAmount = 0;
        for (Expense expense : expenses) {
            if (expense.getAmount() != null) {
                totalAmount += expense.getAmount();
            }
        }

        report.setTotalAmount(totalAmount);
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
