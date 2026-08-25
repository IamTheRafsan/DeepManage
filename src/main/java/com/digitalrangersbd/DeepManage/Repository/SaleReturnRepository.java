package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.SaleReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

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

    @Query("""
        SELECT COALESCE(SUM(sri.price * sri.quantity), 0)
        FROM SaleReturn sr
        JOIN sr.saleReturnItems sri
        WHERE sr.deleted = false
          AND sr.returnDate BETWEEN :startDate AND :endDate
    """)
    java.math.BigDecimal getTotalReturnAmountByDateRange(
            @Param("startDate") java.time.LocalDate startDate,
            @Param("endDate") java.time.LocalDate endDate
    );
}