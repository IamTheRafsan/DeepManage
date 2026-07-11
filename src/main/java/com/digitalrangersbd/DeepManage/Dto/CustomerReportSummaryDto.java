package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@NoArgsConstructor
public class CustomerReportSummaryDto {

    private String customerId;
    private String customerName;
    private Long totalSales;
    private BigDecimal totalAmount;

    public CustomerReportSummaryDto(
            String customerId,
            String customerName,
            Long totalSales,
            BigDecimal totalAmount
    ) {
        this.customerId = customerId;
        this.customerName = customerName;
        this.totalSales = totalSales;
        this.totalAmount = totalAmount;
    }

}
