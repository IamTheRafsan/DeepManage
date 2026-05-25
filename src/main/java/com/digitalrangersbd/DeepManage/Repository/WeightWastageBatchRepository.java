package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.ProductQuantityProjection;
import com.digitalrangersbd.DeepManage.Entity.WeightWastage;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface WeightWastageBatchRepository extends JpaRepository<WeightWastage, Long> {

    @Query("""
        SELECT wwi.purchaseItem.product.id as productId, SUM(wwi.quantity) as quantity
        FROM WeightWastageItem wwi
        JOIN wwi.weightWastage ww
        WHERE ww.deleted = false
        AND (:warehouseId IS NULL OR ww.purchase.warehouse.id = :warehouseId)
        AND wwi.purchaseItem.product.id IN :productIds
        GROUP BY wwi.purchaseItem.product.id
        """)
    List<ProductQuantityProjection> getWeightWastageQuantityGroupedByProductIds(
            @Param("warehouseId") Long warehouseId,
            @Param("productIds") List<Long> productIds
    );
}