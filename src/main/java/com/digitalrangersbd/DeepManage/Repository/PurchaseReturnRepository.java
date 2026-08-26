package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.PurchaseReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public interface PurchaseReturnRepository extends JpaRepository<PurchaseReturn, Long> {

    boolean existsByReference(String reference);

    boolean existsByReferenceAndIdNot(String reference, Long id);

    List<PurchaseReturn> findByDeletedFalse();

    List<PurchaseReturn> findByDeletedFalseOrderByIdDesc();

    org.springframework.data.domain.Page<PurchaseReturn> findByDeletedTrue(org.springframework.data.domain.Pageable pageable);

    /** Total purchase return value (price × qty) filtered by date and warehouse. */
    @Query("""
        SELECT COALESCE(SUM(pri.price * pri.quantity), 0)
        FROM PurchaseReturn pr
        JOIN pr.purchaseReturnItems pri
        WHERE pr.deleted = false
          AND (:startDate IS NULL OR pr.returnDate >= :startDate)
          AND (:endDate IS NULL OR pr.returnDate <= :endDate)
          AND (:warehouseId IS NULL OR pr.purchase.warehouse.id = :warehouseId)
    """)
    BigDecimal getTotalPurchaseReturnAmountByFilters(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("warehouseId") Long warehouseId
    );
}
