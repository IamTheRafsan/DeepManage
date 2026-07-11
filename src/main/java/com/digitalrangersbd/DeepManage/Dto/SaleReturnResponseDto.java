package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.Setter;

import java.time.LocalDate;
import java.util.List;

@Getter
@Setter
public class SaleReturnResponseDto {

    private Long id;
    private String reference;
    private Long saleId;
    private String saleReference;
    private LocalDate returnDate;
    private String reason;

    private BigDecimal totalReturnAmount;
    private float totalReturnQuantity;

    private List<SaleReturnItemResponseDto> items;
}