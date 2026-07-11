package com.digitalrangersbd.DeepManage.Entity;

import com.digitalrangersbd.DeepManage.Enum.ProductStatus;
import com.digitalrangersbd.DeepManage.Enum.UnitOfMeasure;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "product")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class Product extends BaseEntity {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String name;

    @Column(nullable = false, unique = true)
    private String code;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "brand_id")
    private Brand brand;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "category_id")
    private Category category;

    @Column(columnDefinition = "TEXT")
    private String description;

    private Float stock;

    @Enumerated(EnumType.STRING)
    private ProductStatus status;

    @Column(precision = 19, scale = 3)
    private BigDecimal price;

    @Column(precision = 19, scale = 3)
    private BigDecimal costPrice;

    @Column(unique = true)
    private String barcode;

    @Enumerated(EnumType.STRING)
    private UnitOfMeasure unitOfMeasure = UnitOfMeasure.PIECE;

    @Column(precision = 19, scale = 3)
    private BigDecimal openingStock = BigDecimal.ZERO;

    @Column(precision = 19, scale = 3)
    private BigDecimal minimumStockLevel = new BigDecimal("10");

    private boolean reorderAlertEnabled = true;

    
    
    
    
    
    
    
    
    
    
    
    private String imageUrl;

}
