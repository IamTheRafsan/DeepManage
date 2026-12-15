package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Pay a supplier against one purchase. */
@Getter
@Setter
@NoArgsConstructor
public class SupplierPaymentRequestDto {
    private Long purchaseId;
    private BigDecimal amount;
    private Long paymentTypeId;
    private LocalDate paymentDate;
    private String reference;
    private String note;
}
