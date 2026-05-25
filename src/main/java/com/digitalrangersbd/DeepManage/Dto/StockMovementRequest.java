package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import lombok.Builder;
import lombok.Data;
import java.math.BigDecimal;

@Data
@Builder
public class StockMovementRequest {
    private Long productId;
    private Long warehouseId;
    private Long outletId;
    private BigDecimal quantityIn;
    private BigDecimal quantityOut;
    private StockTransactionType transactionType;
    private String sourceReference;
    private String reason;
    private boolean allowNegative;
    private String idempotencyKey;
    private Long version;
}