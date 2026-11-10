package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.PurchaseReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;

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

    /** Total returned quantity for a single purchase item (across all its returns). */
    @Query("""
        SELECT COALESCE(SUM(pri.quantity), 0)
        FROM PurchaseReturn pr
        JOIN pr.purchaseReturnItems pri
        WHERE pr.deleted = false
          AND pri.purchaseItem.id = :purchaseItemId
    """)
    Double sumReturnedQuantityByPurchaseItemId(
            @Param("purchaseItemId") Long purchaseItemId
    );

    /** Count of PurchaseReturn documents linked to a single purchase (respects any purchase-level filter upstream). */
    @Query("""
        SELECT COUNT(pr)
        FROM PurchaseReturn pr
        WHERE pr.deleted = false
          AND pr.purchase.id = :purchaseId
    """)
    long countReturnsByPurchaseId(
            @Param("purchaseId") Long purchaseId
    );

    /** Batch count of PurchaseReturn documents grouped by purchaseId (avoids N+1 queries in reports). */
    @Query("""
        SELECT pr.purchase.id, COUNT(pr)
        FROM PurchaseReturn pr
        WHERE pr.deleted = false
          AND pr.purchase.id IN :purchaseIds
        GROUP BY pr.purchase.id
    """)
    List<Object[]> countReturnsByPurchaseIds(
            @Param("purchaseIds") List<Long> purchaseIds
    );
}
