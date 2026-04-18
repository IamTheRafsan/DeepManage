package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SupplierReportDto {

    private Long purchaseId;
    private String reference;
    private LocalDate purchaseDate;

    private String supplierId;
    private String supplierName;

    private Long productId;
    private String productName;

    private Double price;
    private Float quantity;
    private Double subTotal;

}
