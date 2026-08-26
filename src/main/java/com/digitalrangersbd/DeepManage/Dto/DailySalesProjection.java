package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * One day's gross sales (SUM of price × quantity) for the dashboard 7-day trend.
 * Days with no sales are simply absent from the query result; the service densifies
 * the series to a fixed window ending today, filling the gaps with zero.
 */
public interface DailySalesProjection {
    LocalDate getDay();
    BigDecimal getTotal();
}
