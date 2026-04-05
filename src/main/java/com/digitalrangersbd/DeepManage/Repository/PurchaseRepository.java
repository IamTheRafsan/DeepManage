package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Purchase;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    boolean existsById(Long id);
    boolean existsByReference(String reference);

    List<Purchase> findByDeletedFalse();

    // By date range
    List<Purchase> findByDeletedFalseAndPurchaseDateBetween(LocalDate startDate, LocalDate endDate);

    // By warehouse
    List<Purchase> findByDeletedFalseAndWarehouseId(Long warehouseId);

    // By supplier
    @Query("SELECT p FROM Purchase p WHERE p.supplier.user_id = :supplierId AND p.deleted = false")
    List<Purchase> getActivePurchasesBySupplier(@Param("supplierId") String supplierId);

    // By purchasedBy
    @Query("SELECT p FROM Purchase p WHERE p.purchasedBy.user_id = :userId AND p.deleted = false")
    List<Purchase> getActivePurchasesByPurchasedBy(@Param("userId") String userId);

    // By payment type
    List<Purchase> findByDeletedFalseAndPaymentTypeId(Long paymentTypeId);

    // By product (through PurchaseItem)
    @Query("SELECT DISTINCT p FROM Purchase p JOIN p.purchaseItem pi WHERE pi.product.id = :productId AND p.deleted = false")
    List<Purchase> findByDeletedFalseAndProductId(@Param("productId") Long productId);

    // Date range + warehouse
    List<Purchase> findByDeletedFalseAndPurchaseDateBetweenAndWarehouseId(
            LocalDate startDate, LocalDate endDate, Long warehouseId
    );

    // Date range + supplier
    @Query("SELECT p FROM Purchase p WHERE p.purchaseDate BETWEEN :startDate AND :endDate AND p.supplier.user_id = :supplierId AND p.deleted = false")
    List<Purchase> getActivePurchasesByDateRangeAndSupplier(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("supplierId") String supplierId
    );

    // Date range + purchasedBy
    @Query("SELECT p FROM Purchase p WHERE p.purchaseDate BETWEEN :startDate AND :endDate AND p.purchasedBy.user_id = :userId AND p.deleted = false")
    List<Purchase> getActivePurchasesByDateRangeAndPurchasedBy(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("userId") String userId
    );

    // Date range + payment type
    List<Purchase> findByDeletedFalseAndPurchaseDateBetweenAndPaymentTypeId(
            LocalDate startDate, LocalDate endDate, Long paymentTypeId
    );
}