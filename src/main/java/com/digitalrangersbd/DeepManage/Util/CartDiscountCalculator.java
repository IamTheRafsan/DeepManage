package com.digitalrangersbd.DeepManage.Util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class CartDiscountCalculator {
    private CartDiscountCalculator() {}

    /** Returns the discount to subtract from itemsTotal (never exceeds itemsTotal). */
    public static BigDecimal resolveDiscount(BigDecimal itemsTotal,
                                             BigDecimal discountPercent,
                                             BigDecimal discountAmount) {
        BigDecimal discount = BigDecimal.ZERO;
        if (discountPercent != null && discountPercent.compareTo(BigDecimal.ZERO) > 0) {
            discount = itemsTotal.multiply(discountPercent)
                    .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        } else if (discountAmount != null && discountAmount.compareTo(BigDecimal.ZERO) > 0) {
            discount = discountAmount;
        }
        if (discount.compareTo(itemsTotal) > 0) discount = itemsTotal;
        return discount;
    }
}
