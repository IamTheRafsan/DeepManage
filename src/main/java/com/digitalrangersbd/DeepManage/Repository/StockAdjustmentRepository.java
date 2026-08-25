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

    // All active (non-deleted) adjustments
    List<StockAdjustment> findByDeletedFalse();
    List<StockAdjustment> findByDeletedFalseOrderByIdDesc();

    java.util.Optional<StockAdjustment> findByIdAndDeletedFalse(Long id);

    // By date range
    @Query("SELECT sa FROM StockAdjustment sa WHERE sa.deleted = false AND sa.created_date BETWEEN :startDate AND :endDate")
    List<StockAdjustment> findByCreated_dateBetween(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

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
    @Query("SELECT sa FROM StockAdjustment sa WHERE sa.warehouse.id = :warehouseId AND sa.created_date BETWEEN :startDate AND :endDate")
    List<StockAdjustment> findByCreated_dateBetweenAndWarehouseId(
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate, @Param("warehouseId") Long warehouseId
    );

    // Date range + outlet
    @Query("SELECT sa FROM StockAdjustment sa WHERE sa.outlet.id = :outletId AND sa.created_date BETWEEN :startDate AND :endDate")
    List<StockAdjustment> findByCreated_dateBetweenAndOutletId(
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate, @Param("outletId") Long outletId
    );

    // Date range + adjustment type
    @Query("SELECT sa FROM StockAdjustment sa WHERE sa.adjustmentType = :adjustmentType AND sa.created_date BETWEEN :startDate AND :endDate")
    List<StockAdjustment> findByCreated_dateBetweenAndAdjustmentType(
            @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate, @Param("adjustmentType") StockAdjustmentStatus adjustmentType
    );
}
