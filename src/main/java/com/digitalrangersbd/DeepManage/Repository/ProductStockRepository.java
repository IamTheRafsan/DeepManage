package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.ProductStock;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import jakarta.persistence.LockModeType;

import java.util.List;
import java.util.Optional;

public interface ProductStockRepository extends JpaRepository<ProductStock, Long> {

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT ps FROM ProductStock ps WHERE ps.product.id = :productId AND (:warehouseId IS NULL OR ps.warehouse.id = :warehouseId) AND (:outletId IS NULL OR ps.outlet.id = :outletId)")
    Optional<ProductStock> findByProductAndWarehouseAndOutletForUpdate(
            @Param("productId") Long productId,
            @Param("warehouseId") Long warehouseId,
            @Param("outletId") Long outletId
    );

    @Query("SELECT ps FROM ProductStock ps WHERE ps.product.id = :productId")
    List<ProductStock> findAllByProductId(@Param("productId") Long productId);
}

