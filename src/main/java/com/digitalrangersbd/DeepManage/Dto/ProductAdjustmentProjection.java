package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

public interface ProductAdjustmentProjection {
    Long getProductId();
    BigDecimal getPositiveAdjustment();
    BigDecimal getNegativeAdjustment();
}