package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;
import java.util.List;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class PurchaseReportResponseDto {

    private Long totalPurchases;
    private Long totalReturns;

    private BigDecimal grossCost;
    private BigDecimal returnCost;
    private BigDecimal netCost;

    private double purchasedQuantity;
    private double returnedQuantity;
    private double netQuantity;

    private List<PurchaseReportPurchaseDto> purchases;
}
