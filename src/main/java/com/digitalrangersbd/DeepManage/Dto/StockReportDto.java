package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Enum.StockStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class StockReportDto {
    private long totalProducts;
    private BigDecimal totalStockValue;
    private BigDecimal totalStockQuantity;
    private long lowStockCount;
    private long outOfStockCount;
    private List<ProductStockDto> products;
}