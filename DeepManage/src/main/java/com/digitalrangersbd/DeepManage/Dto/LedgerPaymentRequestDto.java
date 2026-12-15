package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One payment from a customer (or to a supplier) that is spread over their
 * unpaid invoices, oldest first.
 */
@Getter
@Setter
@NoArgsConstructor
public class LedgerPaymentRequestDto {
    private BigDecimal amount;
    private Long paymentTypeId;
    private LocalDate paymentDate;
    /** Optional; one is generated when blank. Shared by every invoice the payment touches. */
    private String reference;
    /** Supplier payments only. */
    private String note;
}
