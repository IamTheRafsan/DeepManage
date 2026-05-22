package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.ExpenseReportDto;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import com.digitalrangersbd.DeepManage.Service.ExpenseReportService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;

@RestController
@RequestMapping("/expense-report")
public class ExpenseReportController {

    private final ExpenseReportService expenseReportService;

    public ExpenseReportController(ExpenseReportService expenseReportService) {
        this.expenseReportService = expenseReportService;
    }

    @GetMapping
    public ResponseEntity<ExpenseReportDto> getExpenseReport(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(required = false) Long outletId,
            @RequestParam(required = false) Long warehouseId,
            @RequestParam(required = false) Long categoryId,
            @RequestParam(required = false) Long paymentTypeId,
            @RequestParam(required = false) String paymentStatus,
            @RequestParam(required = false) String userId,
            @RequestParam(required = false) String reference
    ) {
        try {
            ExpenseReportDto report = expenseReportService.getExpenseReportByFilters(
                    startDate, endDate, outletId, warehouseId, categoryId,
                    paymentTypeId, paymentStatus, userId, reference
            );
            return ResponseEntity.ok(report);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(null);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //View all expenses report (summary)
    @GetMapping("/all")
    public ResponseEntity<ExpenseReportDto> getAllExpensesReport() {
        try {
            return ResponseEntity.ok(expenseReportService.getAllExpensesReport());
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by date range
    @GetMapping("/by-date")
    public ResponseEntity<ExpenseReportDto> getExpensesByDateRange(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByDateRange(startDate, endDate));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by outlet
    @GetMapping("/by-outlet/{outletId}")
    public ResponseEntity<ExpenseReportDto> getExpensesByOutlet(@PathVariable Long outletId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByOutlet(outletId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by warehouse
    @GetMapping("/by-warehouse/{warehouseId}")
    public ResponseEntity<ExpenseReportDto> getExpensesByWarehouse(@PathVariable Long warehouseId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByWarehouse(warehouseId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by expense category
    @GetMapping("/by-category/{categoryId}")
    public ResponseEntity<ExpenseReportDto> getExpensesByCategory(@PathVariable Long categoryId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByCategory(categoryId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by payment type
    @GetMapping("/by-payment-type/{paymentTypeId}")
    public ResponseEntity<ExpenseReportDto> getExpensesByPaymentType(@PathVariable Long paymentTypeId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByPaymentType(paymentTypeId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by payment status (PAID, UNPAID, DUE)
    @GetMapping("/by-status/{status}")
    public ResponseEntity<ExpenseReportDto> getExpensesByStatus(@PathVariable PaymentStatus status) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByStatus(status));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by user
    @GetMapping("/by-user/{userId}")
    public ResponseEntity<ExpenseReportDto> getExpensesByUser(@PathVariable String userId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByUser(userId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by date range + outlet (combined)
    @GetMapping("/by-date-outlet")
    public ResponseEntity<ExpenseReportDto> getExpensesByDateRangeAndOutlet(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long outletId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByDateRangeAndOutlet(startDate, endDate, outletId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by date range + warehouse (combined)
    @GetMapping("/by-date-warehouse")
    public ResponseEntity<ExpenseReportDto> getExpensesByDateRangeAndWarehouse(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long warehouseId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByDateRangeAndWarehouse(startDate, endDate, warehouseId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by date range + category (combined)
    @GetMapping("/by-date-category")
    public ResponseEntity<ExpenseReportDto> getExpensesByDateRangeAndCategory(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long categoryId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByDateRangeAndCategory(startDate, endDate, categoryId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by date range + payment type (combined)
    @GetMapping("/by-date-payment-type")
    public ResponseEntity<ExpenseReportDto> getExpensesByDateRangeAndPaymentType(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam Long paymentTypeId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByDateRangeAndPaymentType(startDate, endDate, paymentTypeId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by date range + status (combined)
    @GetMapping("/by-date-status")
    public ResponseEntity<ExpenseReportDto> getExpensesByDateRangeAndStatus(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam PaymentStatus status) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByDateRangeAndStatus(startDate, endDate, status));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Expenses report by date range + user (combined)
    @GetMapping("/by-date-user")
    public ResponseEntity<ExpenseReportDto> getExpensesByDateRangeAndUser(
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam String userId) {
        try {
            return ResponseEntity.ok(expenseReportService.getExpensesByDateRangeAndUser(startDate, endDate, userId));
        }
        catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

}
