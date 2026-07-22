package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
public class PurchaseReturnItemResponseDto {
    private Long id;
    private Long purchaseItemId;
    private Long productId;
    private String productName;
    private String productCode;
    private BigDecimal price;
    private float quantity;
    private BigDecimal total;
}
