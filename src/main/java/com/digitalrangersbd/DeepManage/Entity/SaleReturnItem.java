package com.digitalrangersbd.DeepManage.Entity;

import com.fasterxml.jackson.annotation.JsonBackReference;
import jakarta.persistence.*;
import lombok.*;

@Entity
@Table(name = "sale_return_item")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SaleReturnItem {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne
    @JoinColumn(name = "sale_return_id")
    @JsonBackReference
    private SaleReturn saleReturn;

    @ManyToOne
    @JoinColumn(name = "sale_item_id", nullable = false)
    private SaleItem saleItem;

    @ManyToOne
    @JoinColumn(name = "product_id", nullable = false)
    private Product product;

    private double price;

    private float quantity;
}