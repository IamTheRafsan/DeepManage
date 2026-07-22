package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.Setter;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.NoArgsConstructor;

@Setter
@Getter
@AllArgsConstructor
@NoArgsConstructor
public class LowStockAlertDto {
    private Long productId;
    private String productName;
    private String productCode;
    private BigDecimal currentStock;
    private BigDecimal minimumStockLevel;
}
