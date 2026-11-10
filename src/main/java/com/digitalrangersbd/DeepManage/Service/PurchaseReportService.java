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
import com.digitalrangersbd.DeepManage.Repository.PurchaseReturnRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

@Service
@Transactional
public class PurchaseReportService {

    private final PurchaseRepository purchaseRepository;
    private final PurchaseReturnRepository purchaseReturnRepository;
    private final RoleAuthorization roleAuthorization;

    public PurchaseReportService(PurchaseRepository purchaseRepository,
                                 PurchaseReturnRepository purchaseReturnRepository,
                                 RoleAuthorization roleAuthorization) {
        this.purchaseRepository = purchaseRepository;
        this.purchaseReturnRepository = purchaseReturnRepository;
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

        BigDecimal grossCost = BigDecimal.ZERO;
        BigDecimal returnCost = BigDecimal.ZERO;
        BigDecimal netCost = BigDecimal.ZERO;

        double purchasedQuantity = 0.0;
        double returnedQuantity = 0.0;
        double netQuantity = 0.0;

        // Batch fetch return counts to avoid N+1 query per purchase
        List<Long> purchaseIds = purchases.stream().map(Purchase::getId).toList();
        Map<Long, Long> returnCountByPurchaseId = purchaseIds.isEmpty()
                ? Map.of()
                : purchaseReturnRepository.countReturnsByPurchaseIds(purchaseIds)
                        .stream()
                        .collect(Collectors.toMap(
                                row -> (Long) row[0],
                                row -> (Long) row[1]
                        ));

        long totalReturns = returnCountByPurchaseId.values().stream().mapToLong(Long::longValue).sum();

        for (Purchase purchase : purchases) {
            PurchaseReportPurchaseDto purchaseDto = mapToPurchaseReportPurchaseDto(purchase);

            purchaseDtos.add(purchaseDto);

            grossCost = grossCost.add(purchaseDto.getGrossCost());
            returnCost = returnCost.add(purchaseDto.getReturnCost());
            netCost = netCost.add(purchaseDto.getNetCost());

            purchasedQuantity += purchaseDto.getGrossQuantity();
            returnedQuantity += purchaseDto.getReturnedQuantity();
            netQuantity += purchaseDto.getNetQuantity();
        }

        report.setTotalPurchases((long) purchases.size());
        report.setTotalReturns(totalReturns);

        report.setGrossCost(grossCost);
        report.setReturnCost(returnCost);
        report.setNetCost(netCost);

        report.setPurchasedQuantity(purchasedQuantity);
        report.setReturnedQuantity(returnedQuantity);
        report.setNetQuantity(netQuantity);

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

        BigDecimal grossCost = BigDecimal.ZERO;
        BigDecimal returnCost = BigDecimal.ZERO;
        BigDecimal netCost = BigDecimal.ZERO;

        double grossQuantity = 0.0;
        double returnedQuantity = 0.0;
        double netQuantity = 0.0;

        if (purchase.getPurchaseItem() != null) {
            for (PurchaseItem item : purchase.getPurchaseItem()) {
                PurchaseReportItemDto itemDto = mapToPurchaseReportItemDto(item);

                itemDtos.add(itemDto);

                grossCost = grossCost.add(itemDto.getGrossTotal());
                returnCost = returnCost.add(itemDto.getReturnTotal());
                netCost = netCost.add(itemDto.getNetTotal());

                grossQuantity += itemDto.getPurchasedQuantity();
                returnedQuantity += itemDto.getReturnedQuantity();
                netQuantity += itemDto.getNetQuantity();
            }
        }

        dto.setGrossCost(grossCost);
        dto.setReturnCost(returnCost);
        dto.setNetCost(netCost);

        dto.setGrossQuantity(grossQuantity);
        dto.setReturnedQuantity(returnedQuantity);
        dto.setNetQuantity(netQuantity);

        dto.setItems(itemDtos);

        return dto;
    }

    // ---- Map PurchaseItem entity to clean item DTO (gross / return / net)
    private PurchaseReportItemDto mapToPurchaseReportItemDto(PurchaseItem item) {

        PurchaseReportItemDto dto = new PurchaseReportItemDto();

        dto.setId(item.getId());

        BigDecimal price = item.getPrice();
        double purchasedQuantity = item.getQuantity();

        Double returnedQuantityValue =
                purchaseReturnRepository.sumReturnedQuantityByPurchaseItemId(item.getId());

        double returnedQuantity = returnedQuantityValue != null
                ? returnedQuantityValue
                : 0.0;

        double netQuantity = purchasedQuantity - returnedQuantity;

        BigDecimal grossTotal = price.multiply(BigDecimal.valueOf(purchasedQuantity));
        BigDecimal returnTotal = price.multiply(BigDecimal.valueOf(returnedQuantity));
        BigDecimal netTotal = grossTotal.subtract(returnTotal);

        dto.setPrice(price);

        dto.setPurchasedQuantity(purchasedQuantity);
        dto.setReturnedQuantity(returnedQuantity);
        dto.setNetQuantity(netQuantity);

        dto.setGrossTotal(grossTotal);
        dto.setReturnTotal(returnTotal);
        dto.setNetTotal(netTotal);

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
}
