package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.ProductQuantityProjection;
import com.digitalrangersbd.DeepManage.Entity.WeightLess;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface WeightLessBatchRepository extends JpaRepository<WeightLess, Long> {

    @Query("""
        SELECT wli.purchaseItem.product.id as productId, SUM(wli.quantity) as quantity
        FROM WeightLessItem wli
        JOIN wli.weightLess wl
        WHERE wl.deleted = false
        AND (:warehouseId IS NULL OR wl.purchase.warehouse.id = :warehouseId)
        AND wli.purchaseItem.product.id IN :productIds
        GROUP BY wli.purchaseItem.product.id
        """)
    List<ProductQuantityProjection> getWeightLessQuantityGroupedByProductIds(
            @Param("warehouseId") Long warehouseId,
            @Param("productIds") List<Long> productIds
    );
}