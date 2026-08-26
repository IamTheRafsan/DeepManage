package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.ProductQuantityProjection;
import com.digitalrangersbd.DeepManage.Dto.TopProductDto;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.data.domain.Pageable;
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

    // ---- Dashboard query ----

    // Best-selling products (all-time) by total quantity sold, for the dashboard
    // "Top Products" list. Limit via Pageable (e.g. PageRequest.of(0, 5)).
    @Query("""
        SELECT new com.digitalrangersbd.DeepManage.Dto.TopProductDto(
            p.id,
            p.name,
            CAST(COALESCE(SUM(si.quantity), 0) AS BigDecimal)
        )
        FROM SaleItem si
        JOIN si.sale s
        JOIN si.product p
        WHERE s.deleted = false
        GROUP BY p.id, p.name
        ORDER BY SUM(si.quantity) DESC
    """)
    List<TopProductDto> findTopSellingProducts(Pageable pageable);
}

