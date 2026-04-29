package com.digitalrangersbd.DeepManage.Dto;

import com.digitalrangersbd.DeepManage.Entity.StockAdjustment;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.util.List;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class StockAdjustmentReportDto {

    private long totalAdjustments;

    private double totalAdjustedQuantity;

    private List<StockAdjustment> adjustments;

}
