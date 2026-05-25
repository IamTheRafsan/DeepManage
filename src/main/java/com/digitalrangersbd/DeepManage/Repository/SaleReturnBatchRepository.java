package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.ProductQuantityProjection;
import com.digitalrangersbd.DeepManage.Entity.SaleReturn;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface SaleReturnBatchRepository extends JpaRepository<SaleReturn, Long> {

    @Query("""
        SELECT sri.product.id as productId, SUM(sri.quantity) as quantity
        FROM SaleReturnItem sri
        JOIN sri.saleReturn sr
        WHERE sr.deleted = false
        AND (:outletId IS NULL OR sr.sale.outlet.id = :outletId)
        AND sri.product.id IN :productIds
        GROUP BY sri.product.id
        """)
    List<ProductQuantityProjection> getReturnedQuantityGroupedByProductIds(
            @Param("outletId") Long outletId,
            @Param("productIds") List<Long> productIds
    );
}