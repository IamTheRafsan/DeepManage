package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.ProductQuantityProjection;
import com.digitalrangersbd.DeepManage.Entity.PurchaseReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface PurchaseReturnBatchRepository extends JpaRepository<PurchaseReturn, Long> {

    /**
     * Returns the total quantity returned to supplier, grouped by product,
     * filtered by warehouse (via the linked purchase) and a list of product IDs.
     * Only non-deleted purchase returns are included.
     */
    @Query("""
        SELECT pri.product.id as productId, SUM(pri.quantity) as quantity
        FROM PurchaseReturnItem pri
        JOIN pri.purchaseReturn pr
        WHERE pr.deleted = false
        AND (:warehouseId IS NULL OR pr.purchase.warehouse.id = :warehouseId)
        AND pri.product.id IN :productIds
        GROUP BY pri.product.id
        """)
    List<ProductQuantityProjection> getPurchaseReturnedQuantityGroupedByProductIds(
            @Param("warehouseId") Long warehouseId,
            @Param("productIds") List<Long> productIds
    );
}
