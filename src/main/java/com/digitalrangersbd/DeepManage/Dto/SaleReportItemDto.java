package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SaleReportItemDto {

    private Long id;

    private Long productId;
    private String productName;
    private String productCode;

    private String brandName;
    private String categoryName;

    private double price;

    private double soldQuantity;
    private double returnedQuantity;
    private double netQuantity;

    private double grossTotal;
    private double returnTotal;
    private double netTotal;
}