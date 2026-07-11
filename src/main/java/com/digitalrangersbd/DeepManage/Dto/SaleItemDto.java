package com.digitalrangersbd.DeepManage.Dto;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.Purchase;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import jakarta.persistence.*;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;


@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SaleItemDto {

    private Long id;

    private Sale sale;

    private Product product;

    private BigDecimal price;

    private float quantity;

    private BigDecimal itemTotal;
}
