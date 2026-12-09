package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/** A sale or purchase as the ledger sees it. */
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LedgerInvoiceDto {
    private Long id;
    private String reference;
    private LocalDate date;
    private BigDecimal total;
    private BigDecimal paid;
    private BigDecimal due;
}
