package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Enum.StockStatus;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;
import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ProductStockDto {
    private Long productId;
    private String productName;
    private String productCode;
    private String brandName;
    private String categoryName;
    private BigDecimal price;          // unit selling price
    private BigDecimal costPrice;      // unit cost price
    private BigDecimal minimumStockLevel;
    private BigDecimal openingStock;
    private BigDecimal currentStock;
    private BigDecimal stockValue;     // retail value: currentStock × selling price
    private BigDecimal stockCostValue; // cost value:   currentStock × cost price

    // Stock movements
    private BigDecimal totalPurchased;
    private BigDecimal totalSold;
    private BigDecimal totalReturned;         // sale returns (customers returning items → stock IN)
    private BigDecimal totalPurchaseReturned; // purchase returns (items returned to supplier → stock OUT)
    private BigDecimal stockTransferredIn;
    private BigDecimal stockTransferredOut;
    private BigDecimal positiveAdjustment;
    private BigDecimal negativeAdjustment;
    private BigDecimal totalWeightLess;
    private BigDecimal totalWeightWastage;

    private StockStatus stockStatus;
}