package com.digitalrangersbd.DeepManage.Entity;

import jakarta.persistence.*;
import lombok.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;

@Entity
@Table(name = "sale_return")
@Setter
@Getter
@NoArgsConstructor
@AllArgsConstructor
public class SaleReturn {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true)
    private String reference;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "sale_id", nullable = false)
    private Sale sale;

    private LocalDate returnDate;

    private String reason;

    @OneToMany(mappedBy = "saleReturn", cascade = CascadeType.ALL, orphanRemoval = true)
    private List<SaleReturnItem> saleReturnItems = new ArrayList<>();

    private LocalDate created_date;
    private LocalTime created_time;
    private String created_by_id;

    private LocalDate updated_date;
    private LocalTime updated_time;
    private String updated_by_id;

    private boolean deleted = false;
    private String deletedById;
    private LocalDate deletedDate;
    private LocalTime deletedTime;
}