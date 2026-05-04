package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class SaleReturnUpdateDto {

    private String reference;
    private LocalDate returnDate;
    private String reason;
    private List<SaleReturnItemDto> items;
}