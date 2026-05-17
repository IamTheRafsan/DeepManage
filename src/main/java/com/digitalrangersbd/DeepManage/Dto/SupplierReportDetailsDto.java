package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SupplierReportDetailsDto {

    private Long purchaseId;
    private String reference;
    private LocalDate purchaseDate;

    private String supplierId;
    private String supplierName;

    private Long productId;
    private String productName;

    private Double price;
    private Double quantity;
    private Double subTotal;

}