package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.PurchaseReportDto;
import com.digitalrangersbd.DeepManage.Entity.Purchase;
import com.digitalrangersbd.DeepManage.Entity.PurchaseItem;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.PurchaseRepository;
import org.springframework.stereotype.Service;

import java.time.LocalDate;
import java.util.List;

@Service
public class PurchaseReportService {

    private final PurchaseRepository purchaseRepository;
    private final RoleAuthorization roleAuthorization;

    public PurchaseReportService(PurchaseRepository purchaseRepository,
                                 RoleAuthorization roleAuthorization) {
        this.purchaseRepository = purchaseRepository;
        this.roleAuthorization = roleAuthorization;
    }

    // ---- Permission check
    private void checkPermission() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewPurchaseReportPermission(userId)) {
            throw new SecurityException("User does not have permission to view purchase reports.");
        }
    }

    private PurchaseReportDto buildReport(List<Purchase> purchases) {
        PurchaseReportDto report = new PurchaseReportDto();
        report.setTotalPurchases(purchases.size());
        report.setPurchases(purchases);

        double totalCost = 0;
        double totalQuantity = 0;

        for (Purchase purchase : purchases) {
            if (purchase.getPurchaseItem() != null) {
                for (PurchaseItem item : purchase.getPurchaseItem()) {
                    totalCost += item.getPrice() * item.getQuantity();
                    totalQuantity += item.getQuantity();
                }
            }
        }

        report.setTotalCost(totalCost);
        report.setTotalQuantity(totalQuantity);

        return report;
    }

    // All purchases
    public PurchaseReportDto getAllPurchaseReport() {
        checkPermission();
        List<Purchase> purchases = purchaseRepository.findByDeletedFalse();
        return buildReport(purchases);
    }

    // By date range
    public PurchaseReportDto getPurchaseByDateRange(LocalDate startDate, LocalDate endDate) {
        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndPurchaseDateBetween(startDate, endDate);
        return buildReport(purchases);
    }

    // By warehouse
    public PurchaseReportDto getPurchaseByWarehouse(Long warehouseId) {
        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndWarehouseId(warehouseId);
        return buildReport(purchases);
    }

    // By supplier
    public PurchaseReportDto getPurchaseBySupplier(String supplierId) {
        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.getActivePurchasesBySupplier(supplierId);
        return buildReport(purchases);
    }

    // By purchasedBy
    public PurchaseReportDto getPurchaseByPurchasedBy(String userId) {
        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.getActivePurchasesByPurchasedBy(userId);
        return buildReport(purchases);
    }

    // By product
    public PurchaseReportDto getPurchaseByProduct(Long productId) {
        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndProductId(productId);
        return buildReport(purchases);
    }

    // By payment type
    public PurchaseReportDto getPurchaseByPaymentType(Long paymentTypeId) {
        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndPaymentTypeId(paymentTypeId);
        return buildReport(purchases);
    }

    // Date range + warehouse
    public PurchaseReportDto getPurchaseByDateRangeAndWarehouse(
            LocalDate startDate, LocalDate endDate, Long warehouseId) {

        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndPurchaseDateBetweenAndWarehouseId(
                        startDate, endDate, warehouseId
                );

        return buildReport(purchases);
    }

    // Date range + supplier
    public PurchaseReportDto getPurchaseByDateRangeAndSupplier(
            LocalDate startDate, LocalDate endDate, String supplierId) {

        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.getActivePurchasesByDateRangeAndSupplier(
                        startDate, endDate, supplierId
                );

        return buildReport(purchases);
    }

    // Date range + purchasedBy
    public PurchaseReportDto getPurchaseByDateRangeAndPurchasedBy(
            LocalDate startDate, LocalDate endDate, String userId) {

        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.getActivePurchasesByDateRangeAndPurchasedBy(
                        startDate, endDate, userId
                );

        return buildReport(purchases);
    }

    // Date range + payment type
    public PurchaseReportDto getPurchaseByDateRangeAndPaymentType(
            LocalDate startDate, LocalDate endDate, Long paymentTypeId) {

        checkPermission();
        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndPurchaseDateBetweenAndPaymentTypeId(
                        startDate, endDate, paymentTypeId
                );

        return buildReport(purchases);
    }
}