package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.SaleReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface SaleReturnRepository extends JpaRepository<SaleReturn, Long> {

    boolean existsByReference(String reference);

    List<SaleReturn> findByDeletedFalse();

    List<SaleReturn> findByDeletedFalseOrderByIdDesc();

    org.springframework.data.domain.Page<SaleReturn> findByDeletedTrue(org.springframework.data.domain.Pageable pageable);

    boolean existsByReferenceAndIdNot(String reference, Long id);

    @Query("""
        SELECT COALESCE(SUM(sri.quantity), 0)
        FROM SaleReturn sr
        JOIN sr.saleReturnItems sri
        WHERE sr.deleted = false
          AND sri.saleItem.id = :saleItemId
    """)
    Double sumReturnedQuantityBySaleItemId(
            @Param("saleItemId") Long saleItemId
    );

    /** Total return amount = price × quantity of all return items in a date range (by returnDate). */
    @Query("""
        SELECT COALESCE(SUM(sri.price * sri.quantity), 0)
        FROM SaleReturn sr
        JOIN sr.saleReturnItems sri
        WHERE sr.deleted = false
          AND (:startDate IS NULL OR sr.returnDate >= :startDate)
          AND (:endDate IS NULL OR sr.returnDate <= :endDate)
    """)
    BigDecimal getTotalReturnAmountByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    /** Count of distinct SaleReturn records in a date range. */
    @Query("""
        SELECT COUNT(sr)
        FROM SaleReturn sr
        WHERE sr.deleted = false
          AND (:startDate IS NULL OR sr.returnDate >= :startDate)
          AND (:endDate IS NULL OR sr.returnDate <= :endDate)
    """)
    long countReturnsByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    /** Total return amount filtered by outlet (via the linked sale's outlet). */
    @Query("""
        SELECT COALESCE(SUM(sri.price * sri.quantity), 0)
        FROM SaleReturn sr
        JOIN sr.saleReturnItems sri
        WHERE sr.deleted = false
          AND (:startDate IS NULL OR sr.returnDate >= :startDate)
          AND (:endDate IS NULL OR sr.returnDate <= :endDate)
          AND (:outletId IS NULL OR sr.sale.outlet.id = :outletId)
    """)
    BigDecimal getTotalReturnAmountByFilters(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId
    );

    /** Count of SaleReturn records filtered by outlet. */
    @Query("""
        SELECT COUNT(sr)
        FROM SaleReturn sr
        WHERE sr.deleted = false
          AND (:startDate IS NULL OR sr.returnDate >= :startDate)
          AND (:endDate IS NULL OR sr.returnDate <= :endDate)
          AND (:outletId IS NULL OR sr.sale.outlet.id = :outletId)
    """)
    long countReturnsByFilters(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId
    );

    /** Count of SaleReturn documents linked to a single sale (respects any sale-level filter upstream). */
    @Query("""
        SELECT COUNT(sr)
        FROM SaleReturn sr
        WHERE sr.deleted = false
          AND sr.sale.id = :saleId
    """)
    long countReturnsBySaleId(
            @Param("saleId") Long saleId
    );
}