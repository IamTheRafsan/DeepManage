package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.DashboardSummaryDto;
import com.digitalrangersbd.DeepManage.Dto.LowStockAlertDto;
import com.digitalrangersbd.DeepManage.Repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.ArrayList;
import java.math.BigDecimal;
import java.util.List;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import com.digitalrangersbd.DeepManage.Entity.Product;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final SaleRepository saleRepository;
    private final PurchaseRepository purchaseRepository;
    private final ExpenseRepository expenseRepository;
    private final DepositRepository depositRepository;
    private final ProductRepository productRepository;
    private final ProductStockRepository productStockRepository;

    public DashboardService(SaleRepository saleRepository, PurchaseRepository purchaseRepository, 
                            ExpenseRepository expenseRepository, DepositRepository depositRepository, 
                            ProductRepository productRepository, ProductStockRepository productStockRepository) {
        this.saleRepository = saleRepository;
        this.purchaseRepository = purchaseRepository;
        this.expenseRepository = expenseRepository;
        this.depositRepository = depositRepository;
        this.productRepository = productRepository;
        this.productStockRepository = productStockRepository;
    }


    public DashboardSummaryDto getDashboardSummary() {
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);

        Double todaySales = saleRepository.getTotalRevenueByDateRange(today, today);
        long todaySalesCount = saleRepository.countByDeletedFalseAndSaleDateBetween(today, today);
        BigDecimal todayPurchases = purchaseRepository.getTotalCostByDateRange(today, today);
        long todayPurchasesCount = purchaseRepository.countByDeletedFalseAndPurchaseDateBetween(today, today);
        
        Double todayExpenses = expenseRepository.getTotalExpenseAmountByDateRange(today, today);
        Double todayDeposits = depositRepository.getTotalDepositAmountByDateRange(today, today);

        long totalProducts = productRepository.countByDeletedFalse();

        List<Product> lowStock = productRepository.findLowStockProducts();
        List<Product> outOfStock = productRepository.findByDeletedFalseAndStock(0f);

        BigDecimal salesDue = saleRepository.getTotalSalesDue(PaymentStatus.PAID);
        BigDecimal purchaseDue = purchaseRepository.getTotalPurchaseDue(PaymentStatus.PAID);

        Double monthlySales = saleRepository.getTotalRevenueByDateRange(monthStart, today);
        BigDecimal todayCogs = saleRepository.getTotalCogsByDateRange(today, today);
        BigDecimal monthlyCogs = saleRepository.getTotalCogsByDateRange(monthStart, today);

        double safeTodaySales = todaySales != null ? todaySales : 0.0;
        double safeTodayCogs = todayCogs != null ? todayCogs.doubleValue() : 0.0;
        double todayProfit = safeTodaySales - safeTodayCogs;

        double safeMonthlySales = monthlySales != null ? monthlySales : 0.0;
        double safeMonthlyCogs = monthlyCogs != null ? monthlyCogs.doubleValue() : 0.0;
        double monthlyProfit = safeMonthlySales - safeMonthlyCogs;

        List<LowStockAlertDto> alerts = lowStock.stream()
                .map(this::toLowStockAlertDto)
                .collect(Collectors.toList());

        return DashboardSummaryDto.builder()
                .todaySales(safeTodaySales)
                .todaySalesCount((int) todaySalesCount)
                .todayPurchases(todayPurchases != null ? todayPurchases.doubleValue() : 0.0)
                .todayPurchasesCount((int) todayPurchasesCount)
                .todayExpenses(todayExpenses != null ? todayExpenses : 0.0)
                .todayDeposits(todayDeposits != null ? todayDeposits : 0.0)
                .totalProducts(totalProducts)
                .lowStockCount(lowStock.size())
                .outOfStockCount(outOfStock.size())
                .totalSalesDue(salesDue != null ? salesDue.doubleValue() : 0.0)
                .totalPurchaseDue(purchaseDue != null ? purchaseDue.doubleValue() : 0.0)
                .todayProfit(todayProfit)
                .monthlySales(safeMonthlySales)
                .monthlyProfit(monthlyProfit)
                .lowStockAlerts(alerts)
                .build();
    }

    private LowStockAlertDto toLowStockAlertDto(Product p) {
        return new LowStockAlertDto(
                p.getId(),
                p.getName(),
                p.getCode(),
                BigDecimal.valueOf(p.getStock()),
                p.getMinimumStockLevel()
        );
    }
}
