package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Setter
@Getter
@NoArgsConstructor
public class PurchaseReturnResponseDto {
    private Long id;
    private String reference;
    private Long purchaseId;
    private String purchaseReference;
    private LocalDate returnDate;
    private String reason;
    private List<PurchaseReturnItemResponseDto> items = new ArrayList<>();
    private BigDecimal totalReturnAmount;
    private float totalReturnQuantity;
}
