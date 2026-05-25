package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.ProductQuantityProjection;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import java.util.List;

public interface SaleBatchRepository extends JpaRepository<Sale, Long> {

    @Query("""
        SELECT si.product.id as productId, SUM(si.quantity) as quantity
        FROM SaleItem si
        JOIN si.sale s
        WHERE s.deleted = false
        AND (:outletId IS NULL OR s.outlet.id = :outletId)
        AND si.product.id IN :productIds
        GROUP BY si.product.id
        """)
    List<ProductQuantityProjection> getSoldQuantityGroupedByProductIds(
            @Param("outletId") Long outletId,
            @Param("productIds") List<Long> productIds
    );
}

