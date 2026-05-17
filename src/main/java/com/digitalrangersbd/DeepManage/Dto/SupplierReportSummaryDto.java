package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SupplierReportSummaryDto {

    private String supplierId;
    private String supplierName;

    private Long productId;
    private String productName;

    private Double totalQuantity;
    private Double totalAmount;

}