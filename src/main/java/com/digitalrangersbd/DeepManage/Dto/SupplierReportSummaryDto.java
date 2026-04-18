package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
public class SupplierReportSummaryDto {

    private String supplierId;
    private String supplierName;
    private Long productId;
    private String productName;
    private Double totalQuantity;
    private Double totalAmount;

    public SupplierReportSummaryDto(
            String supplierId,
            String supplierName,
            Long productId,
            String productName,
            Double totalQuantity,
            Double totalAmount
    ) {
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.productId = productId;
        this.productName = productName;
        this.totalQuantity = totalQuantity;
        this.totalAmount = totalAmount;
    }

}