package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Getter
@Setter
@NoArgsConstructor
public class StockLedgerResponseDto {
    private Long id;
    private String reference;
    private Long productId;
    private String productName;
    private String productCode;
    private Long warehouseId;
    private String warehouseName;
    private Long outletId;
    private String outletName;
    private String transactionType;
    private BigDecimal quantityIn;
    private BigDecimal quantityOut;
    private BigDecimal balanceAfter;
    private String sourceReference;
    private String reason;
    private LocalDate transactionDate;
    private LocalTime transactionTime;
}
