package com.digitalrangersbd.DeepManage.Entity;

import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;

@Entity
@Table(name = "stock_ledger")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class StockLedger {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reference;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "product_id")
    private Product product;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "warehouse_id")
    private Warehouse warehouse;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "outlet_id")
    private Outlet outlet;

    @Enumerated(EnumType.STRING)
    private StockTransactionType transactionType;

    @Column(precision = 19, scale = 3)
    private BigDecimal quantityIn = BigDecimal.ZERO;

    @Column(precision = 19, scale = 3)
    private BigDecimal quantityOut = BigDecimal.ZERO;

    @Column(precision = 19, scale = 3)
    private BigDecimal balanceAfter = BigDecimal.ZERO;

    private String sourceReference;
    private String reason;

    private LocalDate transactionDate;
    private LocalTime transactionTime;
    private String created_by_id;
    private LocalDate created_date;
    private LocalTime created_time;
}