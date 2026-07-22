package com.digitalrangersbd.DeepManage.Util;

import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;

import java.math.BigDecimal;

public final class PaymentStatusResolver {

    private PaymentStatusResolver() {}

    public static PaymentStatus resolve(BigDecimal totalAmount, BigDecimal paidAmount, PaymentStatus requestedStatus) {
        if (requestedStatus != null) {
            return requestedStatus;
        }
        if (paidAmount == null || paidAmount.compareTo(BigDecimal.ZERO) <= 0) {
            return PaymentStatus.UNPAID;
        }
        if (totalAmount != null && paidAmount.compareTo(totalAmount) >= 0) {
            return PaymentStatus.PAID;
        }
        return PaymentStatus.DUE;
    }

    public static BigDecimal dueAmount(BigDecimal totalAmount, BigDecimal paidAmount) {
        if (totalAmount == null) return BigDecimal.ZERO;
        BigDecimal paid = paidAmount == null ? BigDecimal.ZERO : paidAmount;
        BigDecimal due = totalAmount.subtract(paid);
        return due.compareTo(BigDecimal.ZERO) > 0 ? due : BigDecimal.ZERO;
    }
}
