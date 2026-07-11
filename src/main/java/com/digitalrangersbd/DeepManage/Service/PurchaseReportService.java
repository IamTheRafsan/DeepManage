package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.PurchaseReportItemDto;
import com.digitalrangersbd.DeepManage.Dto.PurchaseReportPurchaseDto;
import com.digitalrangersbd.DeepManage.Dto.PurchaseReportResponseDto;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.Purchase;
import com.digitalrangersbd.DeepManage.Entity.PurchaseItem;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.PurchaseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Service
@Transactional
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

    public PurchaseReportResponseDto getPurchaseReportByFilters(
            LocalDate startDate,
            LocalDate endDate,
            Long warehouseId,
            String supplierId,
            String purchasedById,
            Long productId,
            Long paymentTypeId,
            String reference
    ) {
        checkPermission();

        List<Purchase> purchases = purchaseRepository.findPurchaseReportByFilters(
                startDate,
                endDate,
                warehouseId,
                supplierId,
                purchasedById,
                productId,
                paymentTypeId,
                reference
        );

        return buildReport(purchases);
    }

    // ---- Main report builder
    private PurchaseReportResponseDto buildReport(List<Purchase> purchases) {

        PurchaseReportResponseDto report = new PurchaseReportResponseDto();

        List<PurchaseReportPurchaseDto> purchaseDtos = new ArrayList<>();

        double totalCost = 0.0;
        double totalQuantity = 0.0;

        for (Purchase purchase : purchases) {
            PurchaseReportPurchaseDto purchaseDto = mapToPurchaseReportPurchaseDto(purchase);

            purchaseDtos.add(purchaseDto);

            totalCost += purchaseDto.getTotalCost() != null ? purchaseDto.getTotalCost() : 0.0;
            totalQuantity += purchaseDto.getTotalQuantity() != null ? purchaseDto.getTotalQuantity() : 0.0;
        }

        report.setTotalPurchases((long) purchases.size());
        report.setTotalCost(totalCost);
        report.setTotalQuantity(totalQuantity);
        report.setPurchases(purchaseDtos);

        return report;
    }

    // ---- Map Purchase entity to clean Purchase Report Purchase DTO
    private PurchaseReportPurchaseDto mapToPurchaseReportPurchaseDto(Purchase purchase) {

        PurchaseReportPurchaseDto dto = new PurchaseReportPurchaseDto();

        dto.setId(purchase.getId());
        dto.setReference(purchase.getReference());
        dto.setPurchaseDate(purchase.getPurchaseDate());

        if (purchase.getSupplier() != null) {
            dto.setSupplierId(purchase.getSupplier().getUser_id());
            dto.setSupplierName(getFullName(
                    purchase.getSupplier().getFirstName(),
                    purchase.getSupplier().getLastName()
            ));
        }

        if (purchase.getPurchasedBy() != null) {
            dto.setPurchasedById(purchase.getPurchasedBy().getUser_id());
            dto.setPurchasedByName(getFullName(
                    purchase.getPurchasedBy().getFirstName(),
                    purchase.getPurchasedBy().getLastName()
            ));
        }

        if (purchase.getWarehouse() != null) {
            dto.setWarehouseId(purchase.getWarehouse().getId());
            dto.setWarehouseName(purchase.getWarehouse().getName());
        }

        if (purchase.getPaymentType() != null) {
            dto.setPaymentTypeId(purchase.getPaymentType().getId());
            dto.setPaymentTypeName(purchase.getPaymentType().getName());
        }

        List<PurchaseReportItemDto> itemDtos = new ArrayList<>();

        double purchaseTotalCost = 0.0;
        double purchaseTotalQuantity = 0.0;

        if (purchase.getPurchaseItem() != null) {
            for (PurchaseItem item : purchase.getPurchaseItem()) {
                PurchaseReportItemDto itemDto = mapToPurchaseReportItemDto(item);

                itemDtos.add(itemDto);

                purchaseTotalCost += itemDto.getTotal() != null ? itemDto.getTotal().doubleValue() : 0.0;
                purchaseTotalQuantity += itemDto.getQuantity() != null ? itemDto.getQuantity() : 0.0;
            }
        }

        dto.setTotalCost(purchaseTotalCost);
        dto.setTotalQuantity(purchaseTotalQuantity);
        dto.setItems(itemDtos);

        return dto;
    }

    // ---- Map PurchaseItem entity to clean item DTO
    private PurchaseReportItemDto mapToPurchaseReportItemDto(PurchaseItem item) {

        PurchaseReportItemDto dto = new PurchaseReportItemDto();

        dto.setId(item.getId());

        BigDecimal price = item.getPrice();
        double quantity = item.getQuantity();

        dto.setPrice(price);
        dto.setQuantity(quantity);
        dto.setTotal(price.multiply(BigDecimal.valueOf(quantity)));

        if (item.getProduct() != null) {
            Product product = item.getProduct();

            dto.setProductId(product.getId());
            dto.setProductName(product.getName());
            dto.setProductCode(product.getCode());

            if (product.getBrand() != null) {
                dto.setBrandName(product.getBrand().getName());
            }

            if (product.getCategory() != null) {
                dto.setCategoryName(product.getCategory().getName());
            }
        }

        return dto;
    }

    // ---- Full name helper
    private String getFullName(String firstName, String lastName) {
        String first = firstName != null ? firstName : "";
        String last = lastName != null ? lastName : "";

        return (first + " " + last).trim();
    }

    // All purchases
    public PurchaseReportResponseDto getAllPurchaseReport() {
        checkPermission();

        List<Purchase> purchases = purchaseRepository.findByDeletedFalse();

        return buildReport(purchases);
    }

    // By date range
    public PurchaseReportResponseDto getPurchaseByDateRange(LocalDate startDate, LocalDate endDate) {
        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndPurchaseDateBetween(startDate, endDate);

        return buildReport(purchases);
    }

    // By warehouse
    public PurchaseReportResponseDto getPurchaseByWarehouse(Long warehouseId) {
        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndWarehouseId(warehouseId);

        return buildReport(purchases);
    }

    // By supplier
    public PurchaseReportResponseDto getPurchaseBySupplier(String supplierId) {
        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.getActivePurchasesBySupplier(supplierId);

        return buildReport(purchases);
    }

    // By purchasedBy
    public PurchaseReportResponseDto getPurchaseByPurchasedBy(String userId) {
        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.getActivePurchasesByPurchasedBy(userId);

        return buildReport(purchases);
    }

    // By product
    public PurchaseReportResponseDto getPurchaseByProduct(Long productId) {
        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndProductId(productId);

        return buildReport(purchases);
    }

    // By payment type
    public PurchaseReportResponseDto getPurchaseByPaymentType(Long paymentTypeId) {
        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndPaymentTypeId(paymentTypeId);

        return buildReport(purchases);
    }

    // Date range + warehouse
    public PurchaseReportResponseDto getPurchaseByDateRangeAndWarehouse(
            LocalDate startDate, LocalDate endDate, Long warehouseId) {

        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndPurchaseDateBetweenAndWarehouseId(
                        startDate, endDate, warehouseId
                );

        return buildReport(purchases);
    }

    // Date range + supplier
    public PurchaseReportResponseDto getPurchaseByDateRangeAndSupplier(
            LocalDate startDate, LocalDate endDate, String supplierId) {

        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.getActivePurchasesByDateRangeAndSupplier(
                        startDate, endDate, supplierId
                );

        return buildReport(purchases);
    }

    // Date range + purchasedBy
    public PurchaseReportResponseDto getPurchaseByDateRangeAndPurchasedBy(
            LocalDate startDate, LocalDate endDate, String userId) {

        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.getActivePurchasesByDateRangeAndPurchasedBy(
                        startDate, endDate, userId
                );

        return buildReport(purchases);
    }

    // Date range + payment type
    public PurchaseReportResponseDto getPurchaseByDateRangeAndPaymentType(
            LocalDate startDate, LocalDate endDate, Long paymentTypeId) {

        checkPermission();

        List<Purchase> purchases =
                purchaseRepository.findByDeletedFalseAndPurchaseDateBetweenAndPaymentTypeId(
                        startDate, endDate, paymentTypeId
                );

        return buildReport(purchases);
    }
}