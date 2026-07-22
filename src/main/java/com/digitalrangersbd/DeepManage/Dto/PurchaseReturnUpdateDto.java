package com.digitalrangersbd.DeepManage.Dto;

import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

@Setter
@Getter
@NoArgsConstructor
public class PurchaseReturnUpdateDto {
    private String reference;
    private LocalDate returnDate;
    private String reason;
    private List<PurchaseReturnItemDto> items = new ArrayList<>();
}
