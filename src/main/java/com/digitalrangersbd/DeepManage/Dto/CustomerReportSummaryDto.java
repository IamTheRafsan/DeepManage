package com.digitalrangersbd.DeepManage.Dto;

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
    private Double totalAmount;

    public CustomerReportSummaryDto(
            String customerId,
            String customerName,
            Long totalSales,
            Double totalAmount
    ) {
        this.customerId = customerId;
        this.customerName = customerName;
        this.totalSales = totalSales;
        this.totalAmount = totalAmount;
    }

}
