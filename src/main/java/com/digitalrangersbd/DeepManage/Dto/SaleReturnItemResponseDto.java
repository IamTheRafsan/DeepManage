package com.digitalrangersbd.DeepManage.Dto;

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
    private double price;
    private float quantity;
    private double total;
}