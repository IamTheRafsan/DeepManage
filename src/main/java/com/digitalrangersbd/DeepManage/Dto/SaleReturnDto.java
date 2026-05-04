package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class SaleReturnDto {

    private String reference;
    private Long saleId;
    private LocalDate returnDate;
    private String reason;

    private List<SaleReturnItemDto> items;
}