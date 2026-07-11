package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class SupplierReportSummaryDto {

    private String supplierId;
    private String supplierName;

    private Long productId;
    private String productName;

    private BigDecimal totalQuantity;
    private BigDecimal totalAmount;

    public SupplierReportSummaryDto(String supplierId, String supplierName, Long productId, String productName, 
                                    BigDecimal totalQuantity, BigDecimal totalAmount) {
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.productId = productId;
        this.productName = productName;
        this.totalQuantity = totalQuantity;
        this.totalAmount = totalAmount;
    }
}