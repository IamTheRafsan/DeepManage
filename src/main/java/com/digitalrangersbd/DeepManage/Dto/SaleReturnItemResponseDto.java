package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

@Getter
@Setter
public class SaleReturnItemResponseDto {

    private Long id;
    private Long saleItemId;
    private Long productId;
    private String productName;
    private String productCode;
    private BigDecimal price;
    private float quantity;
    private BigDecimal total;
}