package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.ProductQuantityProjection;
import com.digitalrangersbd.DeepManage.Entity.StockTransfer;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface StockTransferBatchRepository extends JpaRepository<StockTransfer, Long> {

    @Query("""
        SELECT sti.product.id as productId, SUM(sti.quantity) as quantity
        FROM StockTransferItem sti
        JOIN sti.stockTransfer st
        WHERE st.deleted = false
        AND (:warehouseId IS NULL OR st.fromWarehouse.id = :warehouseId)
        AND sti.product.id IN :productIds
        GROUP BY sti.product.id
        """)
    List<ProductQuantityProjection> getTransferredOutQuantityGroupedByProductIds(
            @Param("warehouseId") Long warehouseId,
            @Param("productIds") List<Long> productIds
    );

    @Query("""
        SELECT sti.product.id as productId, SUM(sti.quantity) as quantity
        FROM StockTransferItem sti
        JOIN sti.stockTransfer st
        WHERE st.deleted = false
        AND (:warehouseId IS NULL
             OR st.toWarehouse.id = :warehouseId
             OR (st.toWarehouse IS NULL AND st.toOutlet IS NOT NULL AND CAST(st.toOutlet.id AS long) = :warehouseId))
        AND sti.product.id IN :productIds
        GROUP BY sti.product.id
        """)
    List<ProductQuantityProjection> getTransferredInQuantityGroupedByProductIds(
            @Param("warehouseId") Long warehouseId,
            @Param("productIds") List<Long> productIds
    );
}