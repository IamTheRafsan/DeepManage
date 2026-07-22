package com.digitalrangersbd.DeepManage.Util;

import com.digitalrangersbd.DeepManage.Dto.StockMovementRequest;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.Service.StockManagementService;

import java.math.BigDecimal;

public final class StockMovementHelper {

    private StockMovementHelper() {}

    public static void recordStockIn(StockManagementService stockService,
                                     Long productId,
                                     Long warehouseId,
                                     Long outletId,
                                     BigDecimal quantity,
                                     StockTransactionType type,
                                     String sourceReference,
                                     String reason,
                                     String idempotencySuffix) {
        stockService.recordStockMovement(StockMovementRequest.builder()
                .productId(productId)
                .warehouseId(warehouseId)
                .outletId(outletId)
                .quantityIn(quantity)
                .quantityOut(BigDecimal.ZERO)
                .transactionType(type)
                .sourceReference(sourceReference)
                .reason(reason)
                .allowNegative(false)
                .idempotencyKey(buildKey(type, "IN", sourceReference, productId, idempotencySuffix))
                .build());
    }

    public static void recordStockOut(StockManagementService stockService,
                                      Long productId,
                                      Long warehouseId,
                                      Long outletId,
                                      BigDecimal quantity,
                                      StockTransactionType type,
                                      String sourceReference,
                                      String reason,
                                      String idempotencySuffix) {
        stockService.recordStockMovement(StockMovementRequest.builder()
                .productId(productId)
                .warehouseId(warehouseId)
                .outletId(outletId)
                .quantityIn(BigDecimal.ZERO)
                .quantityOut(quantity)
                .transactionType(type)
                .sourceReference(sourceReference)
                .reason(reason)
                .allowNegative(false)
                .idempotencyKey(buildKey(type, "OUT", sourceReference, productId, idempotencySuffix))
                .build());
    }

    public static void reverseStockIn(StockManagementService stockService,
                                      Long productId,
                                      Long warehouseId,
                                      Long outletId,
                                      BigDecimal quantity,
                                      StockTransactionType type,
                                      String sourceReference,
                                      String reason,
                                      String idempotencySuffix) {
        recordStockOut(stockService, productId, warehouseId, outletId, quantity, type,
                sourceReference, "REVERSAL: " + reason, idempotencySuffix + "-REV");
    }

    public static void reverseStockOut(StockManagementService stockService,
                                       Long productId,
                                       Long warehouseId,
                                       Long outletId,
                                       BigDecimal quantity,
                                       StockTransactionType type,
                                       String sourceReference,
                                       String reason,
                                       String idempotencySuffix) {
        recordStockIn(stockService, productId, warehouseId, outletId, quantity, type,
                sourceReference, "REVERSAL: " + reason, idempotencySuffix + "-REV");
    }

    public static BigDecimal toBigDecimal(float quantity) {
        return BigDecimal.valueOf(quantity);
    }

    private static String buildKey(StockTransactionType type, String direction,
                                   String sourceReference, Long productId, String suffix) {
        return type.name() + "-" + direction + "-" + sourceReference + "-" + productId + "-" + suffix;
    }
}
