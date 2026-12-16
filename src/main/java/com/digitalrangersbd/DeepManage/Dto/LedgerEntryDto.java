package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** One line of a customer or supplier statement. */
@Getter
@Setter
@NoArgsConstructor
public class LedgerEntryDto {

    /** A sale or purchase: raises the balance. */
    public static final String INVOICE = "INVOICE";
    /** Paid at the time the sale or purchase was saved: lowers the balance. */
    public static final String PAID_ON_INVOICE = "PAID_ON_INVOICE";
    /** Paid later (a collection or supplier payment): lowers the balance. */
    public static final String PAYMENT = "PAYMENT";

    private String type;
    private LocalDate date;
    private String reference;

    private Long invoiceId;
    private String invoiceReference;

    /** Set for PAYMENT lines only: the collection / supplier-payment id (for deleting it). */
    private Long paymentId;
    private String paymentTypeName;

    private BigDecimal debit = BigDecimal.ZERO;
    private BigDecimal credit = BigDecimal.ZERO;
    /** Running balance after this line. */
    private BigDecimal balance = BigDecimal.ZERO;
}
