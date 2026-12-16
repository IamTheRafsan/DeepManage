package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
public class SupplierPaymentDto {
    private Long id;
    private String reference;
    private LocalDate paymentDate;
    private BigDecimal amount;
    private String note;

    private Long purchaseId;
    private String purchaseReference;
    private BigDecimal purchaseTotalAmount;
    private BigDecimal purchasePaidAmount;
    private BigDecimal purchaseDueAmount;

    private String supplierId;
    private String supplierName;

    private Long paymentTypeId;
    private String paymentTypeName;

    private String userId;
    private String userName;

    private boolean deleted;
    private String created_date;
    private String created_time;
}
