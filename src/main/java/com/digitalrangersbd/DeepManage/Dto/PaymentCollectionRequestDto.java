package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class PaymentCollectionRequestDto {
    private Long saleId;
    private BigDecimal amount;
    private Long paymentTypeId;
    private LocalDate collectionDate;
    private String reference;
}
