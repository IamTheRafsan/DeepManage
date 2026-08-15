// service/StockReportService.java (Complete)
package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.*;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Enum.StockStatus;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class StockReportService {

    private final ProductRepository productRepository;
    private final PurchaseBatchRepository purchaseBatchRepository;
    private final SaleBatchRepository saleBatchRepository;
    private final SaleReturnBatchRepository saleReturnBatchRepository;
    private final StockAdjustmentBatchRepository stockAdjustmentBatchRepository;
    private final StockTransferBatchRepository stockTransferBatchRepository;
    private final WeightLessBatchRepository weightLessBatchRepository;
    private final WeightWastageBatchRepository weightWastageBatchRepository;
    private final RoleAuthorization roleAuthorization;

    private void checkPermission() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewStockReportPermission(userId)
                && !roleAuthorization.hasViewProductPermission(userId)
                && !roleAuthorization.hasViewStockAdjustmentPermission(userId)) {
            throw new SecurityException("User does not have permission to view stock reports.");
        }
    }

    @Transactional(readOnly = true)
    public Page<ProductStockDto> getStockReport(Long warehouseId, Long outletId, Long categoryId,
                                                String status, Pageable pageable) {
        //checkPermission();

        // Get paginated products
        Page<Product> productPage = productRepository.findFilteredProducts(categoryId, pageable);
        List<Long> productIds = productPage.getContent().stream()
                .map(Product::getId)
                .collect(Collectors.toList());

        if (productIds.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }

        // Batch queries
        Map<Long, BigDecimal> purchasedMap = getPurchasedQuantityMap(warehouseId, productIds);
        Map<Long, BigDecimal> soldMap = getSoldQuantityMap(outletId, productIds);
        Map<Long, BigDecimal> returnedMap = getReturnedQuantityMap(outletId, productIds);
        Map<Long, BigDecimal> transferredInMap = getTransferredInQuantityMap(outletId, productIds);
        Map<Long, BigDecimal> transferredOutMap = getTransferredOutQuantityMap(warehouseId, productIds);
        Map<Long, ProductAdjustmentData> adjustmentMap = getAdjustmentMap(warehouseId, outletId, productIds);
        Map<Long, BigDecimal> weightLessMap = getWeightLessQuantityMap(warehouseId, productIds);
        Map<Long, BigDecimal> weightWastageMap = getWeightWastageQuantityMap(warehouseId, productIds);

        List<ProductStockDto> dtos = new ArrayList<>();
        for (Product product : productPage.getContent()) {
            ProductStockDto dto = buildProductStockDto(product, purchasedMap, soldMap, returnedMap,
                    transferredInMap, transferredOutMap, adjustmentMap, weightLessMap, weightWastageMap);
            dtos.add(dto);
        }

        // Apply status filter in memory
        if (status != null && !status.isEmpty()) {
            dtos = dtos.stream()
                    .filter(dto -> dto.getStockStatus().name().equals(status))
                    .collect(Collectors.toList());
        }

        return new PageImpl<>(dtos, pageable, productPage.getTotalElements());
    }

    @Transactional(readOnly = true)
    public Page<ProductStockDto> getDeadStockReport(Long warehouseId, Long outletId, Long categoryId,
                                                    String status, Integer daysThreshold, Pageable pageable) {
        checkPermission();
        
        int days = daysThreshold != null ? daysThreshold : 90;
        java.time.LocalDate thresholdDate = java.time.LocalDate.now().minusDays(days);

        // Get paginated dead stock products
        Page<Product> productPage = productRepository.findDeadStockProducts(categoryId, thresholdDate, pageable);
        List<Long> productIds = productPage.getContent().stream()
                .map(Product::getId)
                .collect(Collectors.toList());

        if (productIds.isEmpty()) {
            return new PageImpl<>(Collections.emptyList(), pageable, 0);
        }

        // Batch queries
        Map<Long, BigDecimal> purchasedMap = getPurchasedQuantityMap(warehouseId, productIds);
        Map<Long, BigDecimal> soldMap = getSoldQuantityMap(outletId, productIds);
        Map<Long, BigDecimal> returnedMap = getReturnedQuantityMap(outletId, productIds);
        Map<Long, BigDecimal> transferredInMap = getTransferredInQuantityMap(outletId, productIds);
        Map<Long, BigDecimal> transferredOutMap = getTransferredOutQuantityMap(warehouseId, productIds);
        Map<Long, ProductAdjustmentData> adjustmentMap = getAdjustmentMap(warehouseId, outletId, productIds);
        Map<Long, BigDecimal> weightLessMap = getWeightLessQuantityMap(warehouseId, productIds);
        Map<Long, BigDecimal> weightWastageMap = getWeightWastageQuantityMap(warehouseId, productIds);

        List<ProductStockDto> dtos = new ArrayList<>();
        for (Product product : productPage.getContent()) {
            ProductStockDto dto = buildProductStockDto(product, purchasedMap, soldMap, returnedMap,
                    transferredInMap, transferredOutMap, adjustmentMap, weightLessMap, weightWastageMap);
                    
            // Only include products that actually have stock > 0
            if (dto.getCurrentStock().compareTo(BigDecimal.ZERO) > 0) {
                dtos.add(dto);
            }
        }

        // Apply status filter in memory if any (though typically dead stock shouldn't filter by OUT_OF_STOCK)
        if (status != null && !status.isEmpty()) {
            dtos = dtos.stream()
                    .filter(dto -> dto.getStockStatus().name().equals(status))
                    .collect(Collectors.toList());
        }

        return new PageImpl<>(dtos, pageable, productPage.getTotalElements());
    }

    private ProductStockDto buildProductStockDto(Product product,
                                                 Map<Long, BigDecimal> purchasedMap,
                                                 Map<Long, BigDecimal> soldMap,
                                                 Map<Long, BigDecimal> returnedMap,
                                                 Map<Long, BigDecimal> transferredInMap,
                                                 Map<Long, BigDecimal> transferredOutMap,
                                                 Map<Long, ProductAdjustmentData> adjustmentMap,
                                                 Map<Long, BigDecimal> weightLessMap,
                                                 Map<Long, BigDecimal> weightWastageMap) {

        BigDecimal purchased = purchasedMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal sold = soldMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal returned = returnedMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal transferredIn = transferredInMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal transferredOut = transferredOutMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal weightLess = weightLessMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal weightWastage = weightWastageMap.getOrDefault(product.getId(), BigDecimal.ZERO);

        ProductAdjustmentData adjustment = adjustmentMap.getOrDefault(product.getId(),
                new ProductAdjustmentData(BigDecimal.ZERO, BigDecimal.ZERO));

        BigDecimal openingStock = product.getOpeningStock() != null ? product.getOpeningStock() : BigDecimal.ZERO;
        BigDecimal minimumStockLevel = product.getMinimumStockLevel() != null ? product.getMinimumStockLevel() : new BigDecimal("10");

        // Calculate current stock
        BigDecimal currentStock = openingStock
                .add(purchased)
                .add(returned)
                .add(transferredIn)
                .add(adjustment.positive)
                .subtract(sold)
                .subtract(transferredOut)
                .subtract(weightLess)
                .subtract(weightWastage)
                .subtract(adjustment.negative);

        // Calculate stock value
        BigDecimal price = product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;
        BigDecimal stockValue = currentStock.multiply(price);

        // Determine stock status
        StockStatus stockStatus;
        if (currentStock.compareTo(BigDecimal.ZERO) <= 0) {
            stockStatus = StockStatus.OUT_OF_STOCK;
        } else if (currentStock.compareTo(minimumStockLevel) <= 0) {
            stockStatus = StockStatus.LOW_STOCK;
        } else {
            stockStatus = StockStatus.IN_STOCK;
        }

        return ProductStockDto.builder()
                .productId(product.getId())
                .productName(product.getName())
                .productCode(product.getCode())
                .brandName(product.getBrand() != null ? product.getBrand().getName() : null)
                .categoryName(product.getCategory() != null ? product.getCategory().getName() : null)
                .price(price)
                .minimumStockLevel(minimumStockLevel)
                .openingStock(openingStock)
                .currentStock(currentStock)
                .stockValue(stockValue)
                .totalPurchased(purchased)
                .totalSold(sold)
                .totalReturned(returned)
                .stockTransferredIn(transferredIn)
                .stockTransferredOut(transferredOut)
                .positiveAdjustment(adjustment.positive)
                .negativeAdjustment(adjustment.negative)
                .totalWeightLess(weightLess)
                .totalWeightWastage(weightWastage)
                .stockStatus(stockStatus)
                .build();
    }

    private Map<Long, BigDecimal> getPurchasedQuantityMap(Long warehouseId, List<Long> productIds) {
        List<ProductQuantityProjection> results = purchaseBatchRepository
                .getPurchasedQuantityGroupedByProductIds(warehouseId, productIds);
        return results.stream()
                .collect(Collectors.toMap(
                        ProductQuantityProjection::getProductId,
                        p -> p.getQuantity() != null ? p.getQuantity() : BigDecimal.ZERO,
                        (v1, v2) -> v1.add(v2)
                ));
    }

    private Map<Long, BigDecimal> getSoldQuantityMap(Long outletId, List<Long> productIds) {
        List<ProductQuantityProjection> results = saleBatchRepository
                .getSoldQuantityGroupedByProductIds(outletId, productIds);
        return results.stream()
                .collect(Collectors.toMap(
                        ProductQuantityProjection::getProductId,
                        p -> p.getQuantity() != null ? p.getQuantity() : BigDecimal.ZERO,
                        (v1, v2) -> v1.add(v2)
                ));
    }

    private Map<Long, BigDecimal> getReturnedQuantityMap(Long outletId, List<Long> productIds) {
        List<ProductQuantityProjection> results = saleReturnBatchRepository
                .getReturnedQuantityGroupedByProductIds(outletId, productIds);
        return results.stream()
                .collect(Collectors.toMap(
                        ProductQuantityProjection::getProductId,
                        p -> p.getQuantity() != null ? p.getQuantity() : BigDecimal.ZERO,
                        (v1, v2) -> v1.add(v2)
                ));
    }

    private Map<Long, BigDecimal> getTransferredInQuantityMap(Long outletId, List<Long> productIds) {
        List<ProductQuantityProjection> results = stockTransferBatchRepository
                .getTransferredInQuantityGroupedByProductIds(outletId, productIds);
        return results.stream()
                .collect(Collectors.toMap(
                        ProductQuantityProjection::getProductId,
                        p -> p.getQuantity() != null ? p.getQuantity() : BigDecimal.ZERO,
                        (v1, v2) -> v1.add(v2)
                ));
    }

    private Map<Long, BigDecimal> getTransferredOutQuantityMap(Long warehouseId, List<Long> productIds) {
        List<ProductQuantityProjection> results = stockTransferBatchRepository
                .getTransferredOutQuantityGroupedByProductIds(warehouseId, productIds);
        return results.stream()
                .collect(Collectors.toMap(
                        ProductQuantityProjection::getProductId,
                        p -> p.getQuantity() != null ? p.getQuantity() : BigDecimal.ZERO,
                        (v1, v2) -> v1.add(v2)
                ));
    }

    private Map<Long, ProductAdjustmentData> getAdjustmentMap(Long warehouseId, Long outletId, List<Long> productIds) {
        List<ProductAdjustmentProjection> results = stockAdjustmentBatchRepository
                .getAdjustmentGroupedByProductIds(warehouseId, outletId, productIds);
        Map<Long, ProductAdjustmentData> map = new HashMap<>();
        for (ProductAdjustmentProjection proj : results) {
            map.put(proj.getProductId(), new ProductAdjustmentData(
                    proj.getPositiveAdjustment() != null ? proj.getPositiveAdjustment() : BigDecimal.ZERO,
                    proj.getNegativeAdjustment() != null ? proj.getNegativeAdjustment() : BigDecimal.ZERO
            ));
        }
        return map;
    }

    private Map<Long, BigDecimal> getWeightLessQuantityMap(Long warehouseId, List<Long> productIds) {
        List<ProductQuantityProjection> results = weightLessBatchRepository
                .getWeightLessQuantityGroupedByProductIds(warehouseId, productIds);
        return results.stream()
                .collect(Collectors.toMap(
                        ProductQuantityProjection::getProductId,
                        p -> p.getQuantity() != null ? p.getQuantity() : BigDecimal.ZERO,
                        (v1, v2) -> v1.add(v2)
                ));
    }

    private Map<Long, BigDecimal> getWeightWastageQuantityMap(Long warehouseId, List<Long> productIds) {
        List<ProductQuantityProjection> results = weightWastageBatchRepository
                .getWeightWastageQuantityGroupedByProductIds(warehouseId, productIds);
        return results.stream()
                .collect(Collectors.toMap(
                        ProductQuantityProjection::getProductId,
                        p -> p.getQuantity() != null ? p.getQuantity() : BigDecimal.ZERO,
                        (v1, v2) -> v1.add(v2)
                ));
    }

    private static class ProductAdjustmentData {
        BigDecimal positive;
        BigDecimal negative;

        ProductAdjustmentData(BigDecimal positive, BigDecimal negative) {
            this.positive = positive;
            this.negative = negative;
        }
    }
}