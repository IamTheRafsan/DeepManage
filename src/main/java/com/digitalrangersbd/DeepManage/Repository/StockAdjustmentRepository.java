package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.StockAdjustment;
import com.digitalrangersbd.DeepManage.Enum.StockAdjustmentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface StockAdjustmentRepository extends JpaRepository<StockAdjustment, Long> {

    boolean existsById(Long id);

    // All adjustments
    List<StockAdjustment> findAll();

    // By date range
    List<StockAdjustment> findByCreatedDateBetween(LocalDate startDate, LocalDate endDate);

    // By warehouse
    List<StockAdjustment> findByWarehouseId(Long warehouseId);

    // By outlet
    List<StockAdjustment> findByOutletId(Long outletId);

    // By adjustment type
    List<StockAdjustment> findByAdjustmentType(StockAdjustmentStatus adjustmentType);

    // By product (through StockAdjustItem join)
    @Query("SELECT DISTINCT sa FROM StockAdjustment sa JOIN sa.stockItems si WHERE si.product.id = :productId")
    List<StockAdjustment> findByProductId(@Param("productId") Long productId);

    // By adjustedBy user
    @Query("SELECT sa FROM StockAdjustment sa WHERE sa.adjustedBy.user_id = :userId")
    List<StockAdjustment> findByAdjustedByUserId(@Param("userId") String userId);

    // Date range + warehouse
    List<StockAdjustment> findByCreatedDateBetweenAndWarehouseId(
            LocalDate startDate, LocalDate endDate, Long warehouseId
    );

    // Date range + outlet
    List<StockAdjustment> findByCreatedDateBetweenAndOutletId(
            LocalDate startDate, LocalDate endDate, Long outletId
    );

    // Date range + adjustment type
    List<StockAdjustment> findByCreatedDateBetweenAndAdjustmentType(
            LocalDate startDate, LocalDate endDate, StockAdjustmentStatus adjustmentType
    );
}
