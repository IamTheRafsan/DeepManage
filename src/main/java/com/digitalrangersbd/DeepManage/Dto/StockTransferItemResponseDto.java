package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Setter
@Getter
@NoArgsConstructor
public class StockTransferItemResponseDto {
    private Long id;
    private Long productId;
    private String productName;
    private String productCode;
    private BigDecimal quantity;
}
