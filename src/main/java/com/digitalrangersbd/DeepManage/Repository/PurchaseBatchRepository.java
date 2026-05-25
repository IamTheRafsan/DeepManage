package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.ProductQuantityProjection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import com.digitalrangersbd.DeepManage.Entity.Purchase;
import java.util.List;

public interface PurchaseBatchRepository extends JpaRepository<Purchase, Long> {

    @Query("""
        SELECT pi.product.id as productId, SUM(pi.quantity) as quantity
        FROM PurchaseItem pi
        JOIN pi.purchase p
        WHERE p.deleted = false
        AND (:warehouseId IS NULL OR p.warehouse.id = :warehouseId)
        GROUP BY pi.product.id
        """)
    List<ProductQuantityProjection> getPurchasedQuantityGrouped(@Param("warehouseId") Long warehouseId);

    @Query("""
        SELECT pi.product.id as productId, SUM(pi.quantity) as quantity
        FROM PurchaseItem pi
        JOIN pi.purchase p
        WHERE p.deleted = false
        AND (:warehouseId IS NULL OR p.warehouse.id = :warehouseId)
        AND pi.product.id IN :productIds
        GROUP BY pi.product.id
        """)
    List<ProductQuantityProjection> getPurchasedQuantityGroupedByProductIds(
            @Param("warehouseId") Long warehouseId,
            @Param("productIds") List<Long> productIds
    );
}