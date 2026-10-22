package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.DashboardSummaryDto;
import com.digitalrangersbd.DeepManage.Dto.DailySalesProjection;
import com.digitalrangersbd.DeepManage.Dto.LowStockAlertDto;
import com.digitalrangersbd.DeepManage.Dto.RecentTransactionDto;
import com.digitalrangersbd.DeepManage.Dto.TopProductDto;
import com.digitalrangersbd.DeepManage.Repository.*;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.time.LocalDate;
import java.util.ArrayList;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import java.util.stream.Collectors;

@Service
@Transactional(readOnly = true)
public class DashboardService {

    private final SaleRepository saleRepository;
    private final SaleReturnRepository saleReturnRepository;
    private final SaleBatchRepository saleBatchRepository;
    private final PurchaseRepository purchaseRepository;
    private final ExpenseRepository expenseRepository;
    private final DepositRepository depositRepository;
    private final ProductRepository productRepository;
    private final ProductStockRepository productStockRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final TenantRepository tenantRepository;

    public DashboardService(SaleRepository saleRepository, SaleReturnRepository saleReturnRepository,
                            SaleBatchRepository saleBatchRepository,
                            PurchaseRepository purchaseRepository, ExpenseRepository expenseRepository,
                            DepositRepository depositRepository, ProductRepository productRepository,
                            ProductStockRepository productStockRepository,
                            CategoryRepository categoryRepository,
                            BrandRepository brandRepository,
                            TenantRepository tenantRepository) {
        this.saleRepository = saleRepository;
        this.saleReturnRepository = saleReturnRepository;
        this.saleBatchRepository = saleBatchRepository;
        this.purchaseRepository = purchaseRepository;
        this.expenseRepository = expenseRepository;
        this.depositRepository = depositRepository;
        this.productRepository = productRepository;
        this.productStockRepository = productStockRepository;
        this.categoryRepository = categoryRepository;
        this.brandRepository = brandRepository;
        this.tenantRepository = tenantRepository;
    }


    @Transactional
    public DashboardSummaryDto getDashboardSummary() {
        LocalDate today = LocalDate.now();
        LocalDate monthStart = today.withDayOfMonth(1);

        Double grossTodaySales = saleRepository.getTotalRevenueByDateRange(today, today);
        BigDecimal todayReturns = saleReturnRepository.getTotalReturnAmountByDateRange(today, today);
        long todaySalesCount = saleRepository.countByDeletedFalseAndSaleDateBetween(today, today);
        BigDecimal todayPurchases = purchaseRepository.getTotalCostByDateRange(today, today);
        long todayPurchasesCount = purchaseRepository.countByDeletedFalseAndPurchaseDateBetween(today, today);
        
        Double todayExpenses = expenseRepository.getTotalExpenseAmountByDateRange(today, today);
        Double todayDeposits = depositRepository.getTotalDepositAmountByDateRange(today, today);

        long totalProducts = productRepository.countByDeletedFalse();
        long totalCategories = categoryRepository.countByDeletedFalse();
        long totalBrands = brandRepository.countByDeletedFalse();
        long totalPurchases = purchaseRepository.countByDeletedFalse();
        long totalSales = saleRepository.countByDeletedFalse();

        String tenantId = TenantContext.getTenantId();
        Integer setup = 0;
        Tenant tenant = null;
        if (!TenantContext.UNSCOPED.equals(tenantId)) {
            tenant = tenantRepository.findById(tenantId).orElse(null);
            if (tenant != null) {
                setup = tenant.getSetup() != null ? tenant.getSetup() : 0;
            }
        }

        boolean isCatDone = totalCategories > 0 || totalProducts > 0;
        boolean isBrDone = totalBrands > 0 || totalProducts > 0;
        boolean isProdDone = totalProducts > 0;
        boolean isPurchDone = totalPurchases > 0;
        boolean isSlDone = totalSales > 0;

        if (isCatDone && isBrDone && isProdDone && isPurchDone && isSlDone) {
            if (tenant != null && (tenant.getSetup() == null || tenant.getSetup() != 1)) {
                tenant.setSetup(1);
                tenantRepository.save(tenant);
                setup = 1;
            }
        }

        List<Product> lowStock = productRepository.findLowStockProducts();
        List<Product> outOfStock = productRepository.findByDeletedFalseAndStock(0f);

        BigDecimal salesDue = saleRepository.getTotalSalesDue(PaymentStatus.PAID);
        BigDecimal purchaseDue = purchaseRepository.getTotalPurchaseDue(PaymentStatus.PAID);

        Double grossMonthlySales = saleRepository.getTotalRevenueByDateRange(monthStart, today);
        BigDecimal monthlyReturns = saleReturnRepository.getTotalReturnAmountByDateRange(monthStart, today);
        BigDecimal todayCogs = saleRepository.getTotalCogsByDateRange(today, today);
        BigDecimal monthlyCogs = saleRepository.getTotalCogsByDateRange(monthStart, today);

        double netTodaySales = (grossTodaySales != null ? grossTodaySales : 0.0) - (todayReturns != null ? todayReturns.doubleValue() : 0.0);
        double safeTodayCogs = todayCogs != null ? todayCogs.doubleValue() : 0.0;
        double todayProfit = netTodaySales - safeTodayCogs;

        double netMonthlySales = (grossMonthlySales != null ? grossMonthlySales : 0.0) - (monthlyReturns != null ? monthlyReturns.doubleValue() : 0.0);
        double safeMonthlyCogs = monthlyCogs != null ? monthlyCogs.doubleValue() : 0.0;
        double monthlyProfit = netMonthlySales - safeMonthlyCogs;

        List<LowStockAlertDto> alerts = lowStock.stream()
                .map(this::toLowStockAlertDto)
                .collect(Collectors.toList());

        // 7-day gross sales trend, densified to one entry per day (oldest first, ending today).
        LocalDate trendStart = today.minusDays(6);
        Map<LocalDate, BigDecimal> salesByDay = new HashMap<>();
        for (DailySalesProjection row : saleRepository.getDailySalesByDateRange(trendStart, today)) {
            if (row.getDay() != null) {
                salesByDay.put(row.getDay(), row.getTotal() != null ? row.getTotal() : BigDecimal.ZERO);
            }
        }
        List<Double> revenueTrend = new ArrayList<>();
        for (int i = 0; i < 7; i++) {
            BigDecimal amount = salesByDay.getOrDefault(trendStart.plusDays(i), BigDecimal.ZERO);
            revenueTrend.add(amount != null ? amount.doubleValue() : 0.0);
        }

        // Recent activity and best sellers (top 5 each).
        Pageable topFive = PageRequest.of(0, 5);
        List<RecentTransactionDto> recentSales = saleRepository.findRecentSales(topFive);
        List<RecentTransactionDto> recentPurchases = purchaseRepository.findRecentPurchases(topFive);
        List<TopProductDto> topProducts = saleBatchRepository.findTopSellingProducts(topFive);

        return DashboardSummaryDto.builder()
                .todaySales(netTodaySales)
                .todaySalesCount((int) todaySalesCount)
                .todayPurchases(todayPurchases != null ? todayPurchases.doubleValue() : 0.0)
                .todayPurchasesCount((int) todayPurchasesCount)
                .todayExpenses(todayExpenses != null ? todayExpenses : 0.0)
                .todayDeposits(todayDeposits != null ? todayDeposits : 0.0)
                .totalProducts(totalProducts)
                .totalCategories(totalCategories)
                .totalBrands(totalBrands)
                .setup(setup)
                .lowStockCount(lowStock.size())
                .outOfStockCount(outOfStock.size())
                .totalSalesDue(salesDue != null ? salesDue.doubleValue() : 0.0)
                .totalPurchaseDue(purchaseDue != null ? purchaseDue.doubleValue() : 0.0)
                .todayProfit(todayProfit)
                .monthlySales(netMonthlySales)
                .monthlyProfit(monthlyProfit)
                .lowStockAlerts(alerts)
                .revenueTrend(revenueTrend)
                .recentSales(recentSales)
                .recentPurchases(recentPurchases)
                .topProducts(topProducts)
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
