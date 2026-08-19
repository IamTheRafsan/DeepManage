package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.StockLedger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;

public interface StockLedgerRepository extends JpaRepository<StockLedger, Long> {

    @Query("SELECT COALESCE(SUM(sl.quantityIn) - SUM(sl.quantityOut), 0) FROM StockLedger sl " +
            "WHERE sl.product.id = :productId " +
            "AND (:warehouseId IS NULL OR sl.warehouse.id = :warehouseId) " +
            "AND (:outletId IS NULL OR sl.outlet.id = :outletId)")
    BigDecimal calculateBalanceForLocation(@Param("productId") Long productId,
                                           @Param("warehouseId") Long warehouseId,
                                           @Param("outletId") Long outletId);

    @Query("SELECT sl FROM StockLedger sl WHERE sl.product.id = :productId ORDER BY sl.transactionDate DESC")
    List<StockLedger> findLatestByProductId(@Param("productId") Long productId);

    @Query("""
        SELECT sl FROM StockLedger sl
        WHERE (:productId IS NULL OR sl.product.id = :productId)
        AND (:warehouseId IS NULL OR sl.warehouse.id = :warehouseId)
        AND (:outletId IS NULL OR sl.outlet.id = :outletId)
        AND (:transactionType IS NULL OR sl.transactionType = :transactionType)
        AND (:fromDate IS NULL OR sl.transactionDate >= :fromDate)
        AND (:toDate IS NULL OR sl.transactionDate <= :toDate)
        AND (:sourceReference IS NULL OR sl.sourceReference = :sourceReference)
        ORDER BY sl.transactionDate DESC, sl.transactionTime DESC, sl.id DESC
        """)
    Page<StockLedger> findFiltered(@Param("productId") Long productId,
                                   @Param("warehouseId") Long warehouseId,
                                   @Param("outletId") Long outletId,
                                   @Param("transactionType") StockTransactionType transactionType,
                                   @Param("fromDate") LocalDate fromDate,
                                   @Param("toDate") LocalDate toDate,
                                   @Param("sourceReference") String sourceReference,
                                   Pageable pageable);
    boolean existsByProductId(Long productId);
}

