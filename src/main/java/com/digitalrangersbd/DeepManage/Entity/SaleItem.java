package com.digitalrangersbd.DeepManage.Entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;

@Entity
@Table(name = "sale_item")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SaleItem extends BaseEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "sale_id")
    @JsonBackReference
    private Sale sale;

    @ManyToOne
    @JoinColumn(name = "product_id")
    private Product product;

    private BigDecimal price;

    private float quantity;

    private BigDecimal discountPercent;

    private BigDecimal discountAmount;

    private BigDecimal taxPercent;

    private BigDecimal taxAmount;

    @Column(precision = 19, scale = 3)
    private BigDecimal costPriceAtSale;

    private BigDecimal itemTotal;
}
