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
import java.time.LocalDate;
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
    private final PurchaseReturnBatchRepository purchaseReturnBatchRepository;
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
        checkPermission();

        boolean statusFilterActive = status != null && !status.isEmpty();

        // Fast path: no status filter, so the DB can paginate the product list directly.
        if (!statusFilterActive) {
            Page<Product> productPage = productRepository.findFilteredProducts(categoryId, pageable);
            if (productPage.isEmpty()) {
                return new PageImpl<>(Collections.emptyList(), pageable, productPage.getTotalElements());
            }
            List<ProductStockDto> dtos = buildDtos(productPage.getContent(), warehouseId, outletId);
            return new PageImpl<>(dtos, pageable, productPage.getTotalElements());
        }

        // Status is DERIVED from stock movements (not a stored column), so it cannot be filtered
        // in the product query. Compute the whole filtered set, filter by status, then paginate the
        // result — otherwise page metadata (totalElements / last) is wrong and rows get dropped.
        List<Product> allProducts = productRepository
                .findFilteredProducts(categoryId, Pageable.unpaged()).getContent();
        List<ProductStockDto> filtered = buildDtos(allProducts, warehouseId, outletId).stream()
                .filter(dto -> dto.getStockStatus().name().equals(status))
                .sorted(Comparator.comparing(ProductStockDto::getProductId))
                .collect(Collectors.toList());
        return paginate(filtered, pageable);
    }

    @Transactional(readOnly = true)
    public Page<ProductStockDto> getDeadStockReport(Long warehouseId, Long outletId, Long categoryId,
                                                    String status, Integer daysThreshold, Pageable pageable) {
        checkPermission();

        int days = daysThreshold != null ? daysThreshold : 90;
        LocalDate thresholdDate = LocalDate.now().minusDays(days);

        // Dead stock always needs post-computation filtering (currentStock > 0, plus an optional
        // status), which the DB query can't express. Compute the full set, filter, then paginate so
        // the page total reflects the rows actually returned.
        List<Product> allProducts = productRepository
                .findDeadStockProducts(categoryId, thresholdDate, Pageable.unpaged()).getContent();

        boolean statusFilterActive = status != null && !status.isEmpty();
        List<ProductStockDto> filtered = buildDtos(allProducts, warehouseId, outletId).stream()
                // Only products that actually have stock on hand are "dead stock".
                .filter(dto -> dto.getCurrentStock().compareTo(BigDecimal.ZERO) > 0)
                .filter(dto -> !statusFilterActive || dto.getStockStatus().name().equals(status))
                .sorted(Comparator.comparing(ProductStockDto::getProductId))
                .collect(Collectors.toList());

        return paginate(filtered, pageable);
    }

    /** Builds a ProductStockDto for every product, batching all movement lookups by product id. */
    private List<ProductStockDto> buildDtos(List<Product> products, Long warehouseId, Long outletId) {
        if (products.isEmpty()) {
            return new ArrayList<>();
        }
        List<Long> productIds = products.stream()
                .map(Product::getId)
                .collect(Collectors.toList());

        Map<Long, BigDecimal> purchasedMap = getPurchasedQuantityMap(warehouseId, productIds);
        Map<Long, BigDecimal> soldMap = getSoldQuantityMap(outletId, productIds);
        Map<Long, BigDecimal> saleReturnedMap = getReturnedQuantityMap(outletId, productIds);
        Map<Long, BigDecimal> purchaseReturnedMap = getPurchaseReturnedQuantityMap(warehouseId, productIds);
        Map<Long, BigDecimal> transferredInMap = getTransferredInQuantityMap(warehouseId, productIds);
        Map<Long, BigDecimal> transferredOutMap = getTransferredOutQuantityMap(warehouseId, productIds);
        Map<Long, ProductAdjustmentData> adjustmentMap = getAdjustmentMap(warehouseId, outletId, productIds);
        Map<Long, BigDecimal> weightLessMap = getWeightLessQuantityMap(warehouseId, productIds);
        Map<Long, BigDecimal> weightWastageMap = getWeightWastageQuantityMap(warehouseId, productIds);

        List<ProductStockDto> dtos = new ArrayList<>();
        for (Product product : products) {
            dtos.add(buildProductStockDto(product, purchasedMap, soldMap, saleReturnedMap, purchaseReturnedMap,
                    transferredInMap, transferredOutMap, adjustmentMap, weightLessMap, weightWastageMap));
        }
        return dtos;
    }

    /** Manual pagination over an already-computed list, preserving a correct total element count. */
    private Page<ProductStockDto> paginate(List<ProductStockDto> list, Pageable pageable) {
        int start = (int) pageable.getOffset();
        if (start >= list.size()) {
            return new PageImpl<>(Collections.emptyList(), pageable, list.size());
        }
        int end = Math.min(start + pageable.getPageSize(), list.size());
        return new PageImpl<>(new ArrayList<>(list.subList(start, end)), pageable, list.size());
    }

    private ProductStockDto buildProductStockDto(Product product,
                                                 Map<Long, BigDecimal> purchasedMap,
                                                 Map<Long, BigDecimal> soldMap,
                                                 Map<Long, BigDecimal> saleReturnedMap,
                                                 Map<Long, BigDecimal> purchaseReturnedMap,
                                                 Map<Long, BigDecimal> transferredInMap,
                                                 Map<Long, BigDecimal> transferredOutMap,
                                                 Map<Long, ProductAdjustmentData> adjustmentMap,
                                                 Map<Long, BigDecimal> weightLessMap,
                                                 Map<Long, BigDecimal> weightWastageMap) {

        BigDecimal purchased = purchasedMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal sold = soldMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        // saleReturned = items returned by customers → stock IN
        BigDecimal saleReturned = saleReturnedMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        // purchaseReturned = items returned to supplier → stock OUT
        BigDecimal purchaseReturned = purchaseReturnedMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal transferredIn = transferredInMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal transferredOut = transferredOutMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal weightLess = weightLessMap.getOrDefault(product.getId(), BigDecimal.ZERO);
        BigDecimal weightWastage = weightWastageMap.getOrDefault(product.getId(), BigDecimal.ZERO);

        ProductAdjustmentData adjustment = adjustmentMap.getOrDefault(product.getId(),
                new ProductAdjustmentData(BigDecimal.ZERO, BigDecimal.ZERO));

        BigDecimal openingStock = product.getOpeningStock() != null ? product.getOpeningStock() : BigDecimal.ZERO;
        BigDecimal minimumStockLevel = product.getMinimumStockLevel() != null ? product.getMinimumStockLevel() : new BigDecimal("10");

        // Calculate current stock
        // saleReturned (customer → us) is stock IN; purchaseReturned (us → supplier) is stock OUT
        BigDecimal currentStock = openingStock
                .add(purchased)
                .add(saleReturned)
                .add(transferredIn)
                .add(adjustment.positive)
                .subtract(sold)
                .subtract(purchaseReturned)
                .subtract(transferredOut)
                .subtract(weightLess)
                .subtract(weightWastage)
                .subtract(adjustment.negative);

        // Stock value on two bases:
        //   stockValue     = retail value  (currentStock × selling price) — potential revenue
        //   stockCostValue = cost value    (currentStock × cost price)    — inventory asset at cost
        BigDecimal price = product.getPrice() != null ? product.getPrice() : BigDecimal.ZERO;
        BigDecimal costPrice = product.getCostPrice() != null ? product.getCostPrice() : BigDecimal.ZERO;
        BigDecimal stockValue = currentStock.multiply(price);
        BigDecimal stockCostValue = currentStock.multiply(costPrice);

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
                .costPrice(costPrice)
                .minimumStockLevel(minimumStockLevel)
                .openingStock(openingStock)
                .currentStock(currentStock)
                .stockValue(stockValue)
                .stockCostValue(stockCostValue)
                .totalPurchased(purchased)
                .totalSold(sold)
                .totalReturned(saleReturned)
                .totalPurchaseReturned(purchaseReturned)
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

    private Map<Long, BigDecimal> getPurchaseReturnedQuantityMap(Long warehouseId, List<Long> productIds) {
        List<ProductQuantityProjection> results = purchaseReturnBatchRepository
                .getPurchaseReturnedQuantityGroupedByProductIds(warehouseId, productIds);
        return results.stream()
                .collect(Collectors.toMap(
                        ProductQuantityProjection::getProductId,
                        p -> p.getQuantity() != null ? p.getQuantity() : BigDecimal.ZERO,
                        (v1, v2) -> v1.add(v2)
                ));
    }

    private Map<Long, BigDecimal> getTransferredInQuantityMap(Long warehouseId, List<Long> productIds) {
        List<ProductQuantityProjection> results = stockTransferBatchRepository
                .getTransferredInQuantityGroupedByProductIds(warehouseId, productIds);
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
