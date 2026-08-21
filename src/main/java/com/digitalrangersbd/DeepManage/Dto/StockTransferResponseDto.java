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
public class StockTransferResponseDto {
    private Long id;
    private String reference;
    private Long fromWarehouseId;
    private String fromWarehouseName;
    private Long toWarehouseId;
    private String toWarehouseName;
    private Long toOutletId;
    private String toOutletName;
    private LocalDate transferDate;
    private String reason;
    private String transferredById;
    private String transferredByName;
    private List<StockTransferItemResponseDto> items = new ArrayList<>();
}
