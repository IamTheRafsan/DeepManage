package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.util.ArrayList;
import java.util.List;

/** What a ledger payment did: how much went to which invoice. */
@Getter
@Setter
@NoArgsConstructor
public class LedgerPaymentResultDto {
    private String reference;
    private BigDecimal amountApplied = BigDecimal.ZERO;
    /** The party's total due after this payment. */
    private BigDecimal remainingDue = BigDecimal.ZERO;
    private List<Allocation> allocations = new ArrayList<>();

    @Getter
    @Setter
    @NoArgsConstructor
    @AllArgsConstructor
    public static class Allocation {
        private Long invoiceId;
        private String invoiceReference;
        private BigDecimal amount;
        /** What is still unpaid on this invoice afterwards. */
        private BigDecimal dueAfter;
    }
}
