package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class CustomerReportDetailsDto {

    private Long saleId;
    private String reference;
    private LocalDate saleDate;

    private String customerId;
    private String customerName;

    private Long outletId;
    private String outletName;

    private Long paymentTypeId;
    private String paymentTypeName;

    private BigDecimal totalAmount;
}
