package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PurchaseReportPurchaseDto {

    private Long id;
    private String reference;
    private LocalDate purchaseDate;

    private String supplierId;
    private String supplierName;

    private String purchasedById;
    private String purchasedByName;

    private Long warehouseId;
    private String warehouseName;

    private Long paymentTypeId;
    private String paymentTypeName;

    private double grossQuantity;
    private double returnedQuantity;
    private double netQuantity;

    private BigDecimal grossCost;
    private BigDecimal returnCost;
    private BigDecimal netCost;

    private List<PurchaseReportItemDto> items;
}
