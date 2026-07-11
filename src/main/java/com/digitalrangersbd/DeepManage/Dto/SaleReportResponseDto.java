package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class SaleReportResponseDto {
    private Long totalSales;
    private Long totalReturns;

    private BigDecimal grossRevenue;
    private BigDecimal returnRevenue;
    private BigDecimal netRevenue;

    private double soldQuantity;
    private double returnedQuantity;
    private double netQuantity;

    private List<SaleReportSaleDto> sales;
}