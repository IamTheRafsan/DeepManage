package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

/** A customer's or supplier's statement for a period, with running balance. */
@Getter
@Setter
@NoArgsConstructor
public class LedgerStatementDto {
    private LedgerPartyDto party;

    private LocalDate from;
    private LocalDate to;

    /** Balance carried in from before {@link #from}; zero when no start date. */
    private BigDecimal openingBalance = BigDecimal.ZERO;
    private BigDecimal totalDebit = BigDecimal.ZERO;
    private BigDecimal totalCredit = BigDecimal.ZERO;
    private BigDecimal closingBalance = BigDecimal.ZERO;

    private List<LedgerEntryDto> entries = new ArrayList<>();

    /** Invoices that still have something unpaid, oldest first. */
    private List<LedgerInvoiceDto> dueInvoices = new ArrayList<>();
}
