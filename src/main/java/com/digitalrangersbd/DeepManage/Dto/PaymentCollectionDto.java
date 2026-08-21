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
public class PaymentCollectionDto {
    private Long id;
    private String reference;
    private LocalDate collectionDate;
    private BigDecimal amount;
    
    private Long saleId;
    private String saleReference;
    private BigDecimal saleTotalAmount;
    private BigDecimal salePaidAmount;
    private BigDecimal saleDueAmount;
    
    private Long paymentTypeId;
    private String paymentTypeName;
    
    private String userId;
    private String userName;
    
    private String created_date;
    private String created_time;
}
