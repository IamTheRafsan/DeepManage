package com.digitalrangersbd.DeepManage.Util;

import java.math.BigDecimal;
import java.math.RoundingMode;

public final class LineItemCalculator {

    private LineItemCalculator() {}

    /**
     * Calculates line item total based purely on percentage discount and percentage tax.
     * Manual discountAmount or taxAmount are ignored or auto-computed from percentages to prevent mismatches.
     */
    public static BigDecimal calculateItemTotal(BigDecimal price, float quantity,
                                                BigDecimal discountPercent, BigDecimal discountAmount,
                                                BigDecimal taxPercent, BigDecimal taxAmount) {
        
        BigDecimal qty = BigDecimal.valueOf(quantity);
        BigDecimal subtotal = price.multiply(qty);

        BigDecimal appliedDiscount = BigDecimal.ZERO;
        if (discountPercent != null && discountPercent.compareTo(BigDecimal.ZERO) > 0) {
            appliedDiscount = subtotal.multiply(discountPercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        } else if (discountAmount != null && discountAmount.compareTo(BigDecimal.ZERO) > 0) {
            appliedDiscount = discountAmount;
        }
        
        if (appliedDiscount.compareTo(subtotal) > 0) {
            appliedDiscount = subtotal;
        }

        BigDecimal afterDiscount = subtotal.subtract(appliedDiscount);

        BigDecimal appliedTax = BigDecimal.ZERO;
        if (taxPercent != null && taxPercent.compareTo(BigDecimal.ZERO) > 0) {
            appliedTax = afterDiscount.multiply(taxPercent).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        } else if (taxAmount != null && taxAmount.compareTo(BigDecimal.ZERO) > 0) {
            appliedTax = taxAmount;
        }

        return afterDiscount.add(appliedTax);
    }
}
