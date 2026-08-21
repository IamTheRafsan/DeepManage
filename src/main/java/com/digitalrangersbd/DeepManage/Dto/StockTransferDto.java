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
public class StockTransferDto {
    private String reference;
    private Long fromWarehouseId;
    private Long toWarehouseId;
    private Long toOutletId;
    private LocalDate transferDate;
    private String reason;
    private String transferredBy;
    private List<StockTransferItemDto> items = new ArrayList<>();
}
