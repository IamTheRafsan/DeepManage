package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.StockAdjustmentReportDto;
import com.digitalrangersbd.DeepManage.Dto.StockReportDto;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.StockAdjustItem;
import com.digitalrangersbd.DeepManage.Entity.StockAdjustment;
import com.digitalrangersbd.DeepManage.Enum.ProductStatus;
import com.digitalrangersbd.DeepManage.Enum.StockAdjustmentStatus;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import com.digitalrangersbd.DeepManage.Repository.StockAdjustmentRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class StockReportService {

    private final ProductRepository productRepository;
    private final StockAdjustmentRepository stockAdjustmentRepository;
    private final RoleAuthorization roleAuthorization;

    public StockReportService(ProductRepository productRepository,
                              StockAdjustmentRepository stockAdjustmentRepository,
                              RoleAuthorization roleAuthorization) {
        this.productRepository = productRepository;
        this.stockAdjustmentRepository = stockAdjustmentRepository;
        this.roleAuthorization = roleAuthorization;
    }

    // ---- Permission check
    private void checkPermission() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewStockReportPermission(userId)) {
            throw new SecurityException("User does not have permission to view stock reports.");
        }
    }

    // ---- Build product stock report
    private StockReportDto buildProductReport(List<Product> products) {
        StockReportDto report = new StockReportDto();
        report.setTotalProducts(products.size());
        report.setProducts(products);

        double totalStockQuantity = 0;
        double totalStockValue = 0;

        for (Product product : products) {
            float stock = product.getStock() != null ? product.getStock() : 0;
            double price = product.getPrice() != null ? product.getPrice() : 0;
            totalStockQuantity += stock;
            totalStockValue += stock * price;
        }

        report.setTotalStockQuantity(totalStockQuantity);
        report.setTotalStockValue(totalStockValue);
        return report;
    }

    // ---- Build stock adjustment report
    private StockAdjustmentReportDto buildAdjustmentReport(List<StockAdjustment> adjustments) {
        StockAdjustmentReportDto report = new StockAdjustmentReportDto();
        report.setTotalAdjustments(adjustments.size());
        report.setAdjustments(adjustments);

        double totalAdjustedQuantity = 0;

        for (StockAdjustment adjustment : adjustments) {
            if (adjustment.getStockItems() != null) {
                for (StockAdjustItem item : adjustment.getStockItems()) {
                    if (item.getAdjustQuantity() != null) {
                        totalAdjustedQuantity += item.getAdjustQuantity();
                    }
                }
            }
        }

        report.setTotalAdjustedQuantity(totalAdjustedQuantity);
        return report;
    }

    // ========== PRODUCT STOCK REPORTS ==========

    // All products stock
    public StockReportDto getAllProductsStockReport() {
        checkPermission();
        List<Product> products = productRepository.findByDeletedFalse();
        return buildProductReport(products);
    }

    // By brand
    public StockReportDto getStockByBrand(Long brandId) {
        checkPermission();
        List<Product> products = productRepository.findByDeletedFalseAndBrandId(brandId);
        return buildProductReport(products);
    }

    // By category
    public StockReportDto getStockByCategory(Long categoryId) {
        checkPermission();
        List<Product> products = productRepository.findByDeletedFalseAndCategoryId(categoryId);
        return buildProductReport(products);
    }

    // By product status
    public StockReportDto getStockByStatus(ProductStatus status) {
        checkPermission();
        List<Product> products = productRepository.findByDeletedFalseAndStatus(status);
        return buildProductReport(products);
    }

    // By brand + category (combined)
    public StockReportDto getStockByBrandAndCategory(Long brandId, Long categoryId) {
        checkPermission();
        List<Product> products = productRepository.findByDeletedFalseAndBrandIdAndCategoryId(brandId, categoryId);
        return buildProductReport(products);
    }

    // Low stock (below threshold)
    public StockReportDto getLowStockReport(Float threshold) {
        checkPermission();
        List<Product> products = productRepository.findByDeletedFalseAndStockLessThan(threshold);
        return buildProductReport(products);
    }

    // Out of stock (stock = 0)
    public StockReportDto getOutOfStockReport() {
        checkPermission();
        List<Product> products = productRepository.findByDeletedFalseAndStock(0f);
        return buildProductReport(products);
    }

    // ========== STOCK ADJUSTMENT REPORTS ==========

    // All adjustments
    public StockAdjustmentReportDto getAllAdjustmentsReport() {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findAll();
        return buildAdjustmentReport(adjustments);
    }

    // By date range
    public StockAdjustmentReportDto getAdjustmentsByDateRange(LocalDate startDate, LocalDate endDate) {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findByCreatedDateBetween(startDate, endDate);
        return buildAdjustmentReport(adjustments);
    }

    // By warehouse
    public StockAdjustmentReportDto getAdjustmentsByWarehouse(Long warehouseId) {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findByWarehouseId(warehouseId);
        return buildAdjustmentReport(adjustments);
    }

    // By outlet
    public StockAdjustmentReportDto getAdjustmentsByOutlet(Long outletId) {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findByOutletId(outletId);
        return buildAdjustmentReport(adjustments);
    }

    // By adjustment type
    public StockAdjustmentReportDto getAdjustmentsByType(StockAdjustmentStatus type) {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findByAdjustmentType(type);
        return buildAdjustmentReport(adjustments);
    }

    // By product
    public StockAdjustmentReportDto getAdjustmentsByProduct(Long productId) {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findByProductId(productId);
        return buildAdjustmentReport(adjustments);
    }

    // By adjustedBy user
    public StockAdjustmentReportDto getAdjustmentsByUser(String userId) {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findByAdjustedByUserId(userId);
        return buildAdjustmentReport(adjustments);
    }

    // Date range + warehouse
    public StockAdjustmentReportDto getAdjustmentsByDateRangeAndWarehouse(LocalDate startDate, LocalDate endDate, Long warehouseId) {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findByCreatedDateBetweenAndWarehouseId(startDate, endDate, warehouseId);
        return buildAdjustmentReport(adjustments);
    }

    // Date range + outlet
    public StockAdjustmentReportDto getAdjustmentsByDateRangeAndOutlet(LocalDate startDate, LocalDate endDate, Long outletId) {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findByCreatedDateBetweenAndOutletId(startDate, endDate, outletId);
        return buildAdjustmentReport(adjustments);
    }

    // Date range + adjustment type
    public StockAdjustmentReportDto getAdjustmentsByDateRangeAndType(LocalDate startDate, LocalDate endDate, StockAdjustmentStatus type) {
        checkPermission();
        List<StockAdjustment> adjustments = stockAdjustmentRepository.findByCreatedDateBetweenAndAdjustmentType(startDate, endDate, type);
        return buildAdjustmentReport(adjustments);
    }

}
