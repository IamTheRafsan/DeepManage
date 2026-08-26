package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.PartyOptionDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierReportDetailsDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierReportSummaryDto;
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
public class SupplierReportService {

    private final PurchaseRepository purchaseRepository;
    private final RoleAuthorization roleAuthorization;

    public SupplierReportService(
            PurchaseRepository purchaseRepository,
            RoleAuthorization roleAuthorization
    ) {
        this.purchaseRepository = purchaseRepository;
        this.roleAuthorization = roleAuthorization;
    }

    private void checkPermission() {
        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewPurchaseReportPermission(userId)) {
            throw new SecurityException(
                    "User does not have permission to view supplier reports."
            );
        }
    }

    // PARTY PICKER — the distinct suppliers this report can be filtered by.
    // Same permission gate as the report itself.
    public List<PartyOptionDto> getReportSuppliers() {
        checkPermission();

        return purchaseRepository.findDistinctPurchaseSuppliers();
    }

    public List<SupplierReportSummaryDto> getSupplierSummary(
            String supplierId,
            Long productId,
            LocalDate startDate,
            LocalDate endDate
    ) {
        checkPermission();

        List<Purchase> purchases = purchaseRepository.findSupplierReportPurchases(
                supplierId,
                productId,
                startDate,
                endDate
        );

        List<SupplierReportSummaryDto> summary = new ArrayList<>();

        for (Purchase purchase : purchases) {
            if (purchase.getPurchaseItem() == null) {
                continue;
            }

            for (PurchaseItem item : purchase.getPurchaseItem()) {
                if (item == null) {
                    continue;
                }

                if (productId != null) {
                    if (item.getProduct() == null ||
                            item.getProduct().getId() == null ||
                            !productId.equals(item.getProduct().getId())) {
                        continue;
                    }
                }

                String currentSupplierId = null;
                String currentSupplierName = null;

                if (purchase.getSupplier() != null) {
                    currentSupplierId = purchase.getSupplier().getUser_id();
                    currentSupplierName = getFullName(
                            purchase.getSupplier().getFirstName(),
                            purchase.getSupplier().getLastName()
                    );
                }

                Long currentProductId = null;
                String currentProductName = null;

                if (item.getProduct() != null) {
                    currentProductId = item.getProduct().getId();
                    currentProductName = item.getProduct().getName();
                }

                BigDecimal price = item.getPrice();
                double quantity = item.getQuantity();
                BigDecimal subTotal = price.multiply(BigDecimal.valueOf(quantity));

                SupplierReportSummaryDto existing = findExistingSummary(
                        summary,
                        currentSupplierId,
                        currentProductId
                );

                if (existing == null) {
                    SupplierReportSummaryDto dto = new SupplierReportSummaryDto();

                    dto.setSupplierId(currentSupplierId);
                    dto.setSupplierName(currentSupplierName);
                    dto.setProductId(currentProductId);
                    dto.setProductName(currentProductName);
                    dto.setTotalQuantity(BigDecimal.valueOf(quantity));
                    dto.setTotalAmount(subTotal);

                    summary.add(dto);
                } else {
                    BigDecimal oldQuantity = existing.getTotalQuantity() != null
                            ? existing.getTotalQuantity()
                            : BigDecimal.ZERO;

                    BigDecimal oldAmount = existing.getTotalAmount() != null
                            ? existing.getTotalAmount()
                            : BigDecimal.ZERO;

                    existing.setTotalQuantity(oldQuantity.add(BigDecimal.valueOf(quantity)));
                    existing.setTotalAmount(oldAmount.add(subTotal));
                }
            }
        }

        return summary;
    }

    public List<SupplierReportDetailsDto> getSupplierDetails(
            String supplierId,
            Long productId,
            LocalDate startDate,
            LocalDate endDate
    ) {
        checkPermission();

        List<Purchase> purchases = purchaseRepository.findSupplierReportPurchases(
                supplierId,
                productId,
                startDate,
                endDate
        );

        List<SupplierReportDetailsDto> details = new ArrayList<>();

        for (Purchase purchase : purchases) {
            if (purchase.getPurchaseItem() == null) {
                continue;
            }

            for (PurchaseItem item : purchase.getPurchaseItem()) {
                if (item == null) {
                    continue;
                }

                if (productId != null) {
                    if (item.getProduct() == null ||
                            item.getProduct().getId() == null ||
                            !productId.equals(item.getProduct().getId())) {
                        continue;
                    }
                }

                SupplierReportDetailsDto dto = new SupplierReportDetailsDto();

                dto.setPurchaseId(purchase.getId());
                dto.setReference(purchase.getReference());
                dto.setPurchaseDate(purchase.getPurchaseDate());

                if (purchase.getSupplier() != null) {
                    dto.setSupplierId(purchase.getSupplier().getUser_id());
                    dto.setSupplierName(getFullName(
                            purchase.getSupplier().getFirstName(),
                            purchase.getSupplier().getLastName()
                    ));
                }

                if (item.getProduct() != null) {
                    dto.setProductId(item.getProduct().getId());
                    dto.setProductName(item.getProduct().getName());
                }

                BigDecimal price = item.getPrice();
                double quantity = item.getQuantity();
                BigDecimal subTotal = price.multiply(BigDecimal.valueOf(quantity));

                dto.setPrice(price);
                dto.setQuantity(BigDecimal.valueOf(quantity));
                dto.setSubTotal(subTotal);

                details.add(dto);
            }
        }

        return details;
    }

    private SupplierReportSummaryDto findExistingSummary(
            List<SupplierReportSummaryDto> summary,
            String supplierId,
            Long productId
    ) {
        for (SupplierReportSummaryDto dto : summary) {
            boolean sameSupplier;

            if (supplierId == null) {
                sameSupplier = dto.getSupplierId() == null;
            } else {
                sameSupplier = supplierId.equals(dto.getSupplierId());
            }

            boolean sameProduct;

            if (productId == null) {
                sameProduct = dto.getProductId() == null;
            } else {
                sameProduct = productId.equals(dto.getProductId());
            }

            if (sameSupplier && sameProduct) {
                return dto;
            }
        }

        return null;
    }

    private String getFullName(String firstName, String lastName) {
        String first = firstName != null ? firstName : "";
        String last = lastName != null ? lastName : "";

        return (first + " " + last).trim();
    }
}