package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ProfitLossExpenseCategoryDto {

    private Long categoryId;
    private String categoryName;
    private BigDecimal totalAmount;
    private long count;

}
