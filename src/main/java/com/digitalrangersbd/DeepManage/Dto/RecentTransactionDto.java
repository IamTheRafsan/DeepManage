package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * A single recent sale or purchase, used by the dashboard "Recent Activity" feed.
 * {@code partyName} is the customer (for sales) or supplier (for purchases); it may be
 * blank for walk-in sales / suppliers with no name on record. {@code amount} is the
 * document total ({@code totalAmount}), i.e. after discounts.
 *
 * Field order matches the JPQL constructor projections in SaleRepository / PurchaseRepository.
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class RecentTransactionDto {
    private Long id;
    private String reference;
    private String partyName;
    private LocalDate date;
    private BigDecimal amount;
}
