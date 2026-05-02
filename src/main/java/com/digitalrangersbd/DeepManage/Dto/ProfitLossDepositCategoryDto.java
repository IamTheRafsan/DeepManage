package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class ProfitLossDepositCategoryDto {

    private Long categoryId;
    private String categoryName;
    private double totalAmount;
    private long count;

}
