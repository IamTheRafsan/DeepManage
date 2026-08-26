package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

/**
 * A best-selling product for the dashboard "Top Products" list, ranked by total
 * quantity sold across all non-deleted sales. {@code quantitySold} is kept as
 * BigDecimal for consistency with the app's other quantity projections.
 *
 * Field order matches the JPQL constructor projection in SaleBatchRepository.
 */
@Getter
@Setter
@AllArgsConstructor
@NoArgsConstructor
public class TopProductDto {
    private Long productId;
    private String productName;
    private BigDecimal quantitySold;
}
