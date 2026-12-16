package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One customer's (or supplier's) running account: what they bought, what they
 * paid and what is still owed. Used by both the customer and supplier ledgers.
 */
@Getter
@Setter
@NoArgsConstructor
public class LedgerPartyDto {
    private String partyId;
    private String name;
    private String mobile;

    /** Sum of all live invoices (sales or purchases). */
    private BigDecimal totalAmount = BigDecimal.ZERO;
    private BigDecimal totalPaid = BigDecimal.ZERO;
    /** Sum of each invoice's unpaid part; never negative. */
    private BigDecimal totalDue = BigDecimal.ZERO;

    private long dueInvoiceCount;
    private long invoiceCount;
    private LocalDate lastInvoiceDate;
    /** Latest payment made after an invoice was saved (collection / supplier payment). */
    private LocalDate lastPaymentDate;
}
