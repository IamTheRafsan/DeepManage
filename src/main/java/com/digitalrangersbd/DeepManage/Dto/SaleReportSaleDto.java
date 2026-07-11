package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class SaleReportSaleDto {

    private Long id;
    private String reference;
    private LocalDate saleDate;

    private String customerId;
    private String customerName;

    private String soldById;
    private String soldByName;

    private Long outletId;
    private String outletName;

    private Long paymentTypeId;
    private String paymentTypeName;

    private double grossQuantity;
    private double returnedQuantity;
    private double netQuantity;

    private BigDecimal grossRevenue;
    private BigDecimal returnRevenue;
    private BigDecimal netRevenue;

    private List<SaleReportItemDto> items;
}