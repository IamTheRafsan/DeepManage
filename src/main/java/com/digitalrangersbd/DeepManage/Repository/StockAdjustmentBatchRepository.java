// repository/StockAdjustmentBatchRepository.java (Add missing method)
package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.ProductAdjustmentProjection;
import com.digitalrangersbd.DeepManage.Entity.StockAdjustment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface StockAdjustmentBatchRepository extends JpaRepository<StockAdjustment, Long> {

    @Query("""
        SELECT sai.product.id as productId,
               SUM(CASE WHEN sa.adjustmentType = 'INCREASE' THEN sai.adjustQuantity ELSE 0 END) as positiveAdjustment,
               SUM(CASE WHEN sa.adjustmentType = 'DECREASE' THEN sai.adjustQuantity ELSE 0 END) as negativeAdjustment
        FROM StockAdjustItem sai
        JOIN sai.stockAdjustment sa
        WHERE sa.deleted = false
        AND (:warehouseId IS NULL OR sa.warehouse.id = :warehouseId)
        AND (:outletId IS NULL OR sa.outlet.id = :outletId)
        AND sai.product.id IN :productIds
        GROUP BY sai.product.id
        """)
    List<ProductAdjustmentProjection> getAdjustmentGroupedByProductIds(
            @Param("warehouseId") Long warehouseId,
            @Param("outletId") Long outletId,
            @Param("productIds") List<Long> productIds
    );
}