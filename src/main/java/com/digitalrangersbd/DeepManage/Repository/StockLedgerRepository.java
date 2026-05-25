package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.StockLedger;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.math.BigDecimal;
import java.util.List;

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
}

