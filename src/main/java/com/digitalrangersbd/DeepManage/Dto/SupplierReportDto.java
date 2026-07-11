package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Setter
@Getter
@NoArgsConstructor
public class SupplierReportDto {

    private Long purchaseId;
    private String reference;
    private LocalDate purchaseDate;

    private String supplierId;
    private String supplierName;

    private Long productId;
    private String productName;

    private BigDecimal price;
    private BigDecimal quantity;
    private BigDecimal subTotal;

    public SupplierReportDto(Long purchaseId, String reference, LocalDate purchaseDate, String supplierId, 
                             String supplierName, Long productId, String productName, BigDecimal price, 
                             BigDecimal quantity, BigDecimal subTotal) {
        this.purchaseId = purchaseId;
        this.reference = reference;
        this.purchaseDate = purchaseDate;
        this.supplierId = supplierId;
        this.supplierName = supplierName;
        this.productId = productId;
        this.productName = productName;
        this.price = price;
        this.quantity = quantity;
        this.subTotal = subTotal;
    }
}
