package com.digitalrangersbd.DeepManage.Dto;

import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
public class LocationStockDto {
    private String locationType; // "WAREHOUSE" or "OUTLET"
    private Long locationId;
    private String locationName;
    private BigDecimal stock;
}
