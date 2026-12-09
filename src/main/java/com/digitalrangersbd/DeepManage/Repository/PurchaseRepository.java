package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.PartyOptionDto;
import com.digitalrangersbd.DeepManage.Dto.RecentTransactionDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierReportDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierReportSummaryDto;
import com.digitalrangersbd.DeepManage.Entity.Purchase;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.math.BigDecimal;

public interface PurchaseRepository extends JpaRepository<Purchase, Long> {

    boolean existsById(Long id);
    boolean existsByReference(String reference);

    List<Purchase> findByDeletedFalse();
    long countByDeletedFalse();
    Page<Purchase> findByDeletedFalse(Pageable pageable);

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

    // Supplier Report Details
    @Query("""
    SELECT new com.digitalrangersbd.DeepManage.Dto.SupplierReportDto(
        p.id,
        p.reference,
        p.purchaseDate,
        s.user_id,
        CONCAT(
            COALESCE(s.firstName, ''),
            CASE
                WHEN s.lastName IS NOT NULL AND s.lastName <> '' THEN CONCAT(' ', s.lastName)
                ELSE ''
            END
        ),
        pr.id,
        pr.name,
        pi.price,
        CAST(pi.quantity AS BigDecimal),
        CAST((pi.price * pi.quantity) AS BigDecimal)
    )
    FROM Purchase p
    JOIN p.supplier s
    JOIN p.purchaseItem pi
    JOIN pi.product pr
    WHERE p.deleted = false
      AND (:supplierId IS NULL OR s.user_id = :supplierId)
      AND (:productId IS NULL OR pr.id = :productId)
      AND (:startDate IS NULL OR p.purchaseDate >= :startDate)
      AND (:endDate IS NULL OR p.purchaseDate <= :endDate)
    ORDER BY p.purchaseDate DESC, p.id DESC
""")
    List<SupplierReportDto> getSupplierReportDetails(
            @Param("supplierId") String supplierId,
            @Param("productId") Long productId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Supplier Report Summary
    @Query("""
    SELECT new com.digitalrangersbd.DeepManage.Dto.SupplierReportSummaryDto(
        s.user_id,
        CONCAT(
            COALESCE(s.firstName, ''),
            CASE
                WHEN s.lastName IS NOT NULL AND s.lastName <> '' THEN CONCAT(' ', s.lastName)
                ELSE ''
            END
        ),
        pr.id,
        pr.name,
        COALESCE(CAST(SUM(pi.quantity) AS BigDecimal), CAST(0 AS BigDecimal)),
        COALESCE(CAST(SUM(pi.price * pi.quantity) AS BigDecimal), CAST(0 AS BigDecimal))
    )
    FROM Purchase p
    JOIN p.supplier s
    JOIN p.purchaseItem pi
    JOIN pi.product pr
    WHERE p.deleted = false
      AND (:supplierId IS NULL OR s.user_id = :supplierId)
      AND (:productId IS NULL OR pr.id = :productId)
      AND (:startDate IS NULL OR p.purchaseDate >= :startDate)
      AND (:endDate IS NULL OR p.purchaseDate <= :endDate)
    GROUP BY s.user_id, s.firstName, s.lastName, pr.id, pr.name
    ORDER BY COALESCE(SUM(pi.price * pi.quantity), 0) DESC
""")
    List<SupplierReportSummaryDto> getSupplierReportSummary(
            @Param("supplierId") String supplierId,
            @Param("productId") Long productId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Distinct suppliers to populate the Supplier Report party picker.
    // Mirror of SaleRepository.findDistinctSaleCustomers: derived from purchases
    // so the dropdown only offers parties actually purchased from, never
    // customers/staff/admins. Grouping (not DISTINCT on the CONCAT) keeps
    // same-named suppliers as separate id-keyed options.
    @Query("""
        SELECT new com.digitalrangersbd.DeepManage.Dto.PartyOptionDto(
            s.user_id,
            CONCAT(
                COALESCE(s.firstName, ''),
                CASE WHEN s.lastName IS NOT NULL AND s.lastName <> '' THEN CONCAT(' ', s.lastName) ELSE '' END
            )
        )
        FROM Purchase p
        JOIN p.supplier s
        WHERE p.deleted = false
        GROUP BY s.user_id, s.firstName, s.lastName
        ORDER BY s.firstName, s.lastName
    """)
    List<PartyOptionDto> findDistinctPurchaseSuppliers();

    // ---- Profit & Loss Report queries ----

    // Total COGS (all-time)
    @Query("""
        SELECT COALESCE(SUM(pi.price * pi.quantity), 0)
        FROM Purchase p
        JOIN p.purchaseItem pi
        WHERE p.deleted = false
    """)
    BigDecimal getTotalCost();

    // Total COGS by date range
    @Query("""
        SELECT COALESCE(SUM(pi.price * pi.quantity), 0)
        FROM Purchase p
        JOIN p.purchaseItem pi
        WHERE p.deleted = false
          AND p.purchaseDate BETWEEN :startDate AND :endDate
    """)
    BigDecimal getTotalCostByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Count purchases by date range
    long countByDeletedFalseAndPurchaseDateBetween(LocalDate startDate, LocalDate endDate);

    @Query("""
        SELECT COALESCE(SUM(p.totalAmount - p.paidAmount), 0)
        FROM Purchase p
        WHERE p.deleted = false AND p.paymentStatus <> :paid
    """)
    BigDecimal getTotalPurchaseDue(@Param("paid") PaymentStatus paid);

    // ---- Dashboard queries ----

    // Most recent purchases for the dashboard activity feed (limit via Pageable, e.g.
    // PageRequest.of(0, 5)). LEFT JOIN so purchases with no supplier on record are still included.
    @Query("""
        SELECT new com.digitalrangersbd.DeepManage.Dto.RecentTransactionDto(
            p.id,
            p.reference,
            CONCAT(
                COALESCE(sup.firstName, ''),
                CASE WHEN sup.lastName IS NOT NULL AND sup.lastName <> '' THEN CONCAT(' ', sup.lastName) ELSE '' END
            ),
            p.purchaseDate,
            p.totalAmount
        )
        FROM Purchase p
        LEFT JOIN p.supplier sup
        WHERE p.deleted = false
        ORDER BY p.purchaseDate DESC, p.id DESC
    """)
    List<RecentTransactionDto> findRecentPurchases(Pageable pageable);

    //Filter Ui for Purchase Report
    @Query("""
        SELECT DISTINCT p
        FROM Purchase p
        LEFT JOIN p.purchaseItem pi
        WHERE p.deleted = false
          AND (:startDate IS NULL OR p.purchaseDate >= :startDate)
          AND (:endDate IS NULL OR p.purchaseDate <= :endDate)
          AND (:warehouseId IS NULL OR p.warehouse.id = :warehouseId)
          AND (:supplierId IS NULL OR p.supplier.user_id = :supplierId)
          AND (:purchasedById IS NULL OR p.purchasedBy.user_id = :purchasedById)
          AND (:productId IS NULL OR pi.product.id = :productId)
          AND (:paymentTypeId IS NULL OR p.paymentType.id = :paymentTypeId)
          AND (:reference IS NULL OR LOWER(p.reference) LIKE LOWER(CONCAT('%', :reference, '%')))
    """)
    List<Purchase> findPurchaseReportByFilters(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("warehouseId") Long warehouseId,
            @Param("supplierId") String supplierId,
            @Param("purchasedById") String purchasedById,
            @Param("productId") Long productId,
            @Param("paymentTypeId") Long paymentTypeId,
            @Param("reference") String reference
    );

    //For Supplier Report
    @Query("""
    SELECT DISTINCT p
    FROM Purchase p
    LEFT JOIN FETCH p.supplier
    LEFT JOIN FETCH p.purchaseItem pi
    LEFT JOIN FETCH pi.product
    WHERE p.deleted = false
      AND (:supplierId IS NULL OR p.supplier.user_id = :supplierId)
      AND (:startDate IS NULL OR p.purchaseDate >= :startDate)
      AND (:endDate IS NULL OR p.purchaseDate <= :endDate)
      AND (:productId IS NULL OR pi.product.id = :productId)
""")
    List<Purchase> findSupplierReportPurchases(
            @Param("supplierId") String supplierId,
            @Param("productId") Long productId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );


    // --- Supplier ledger ---

    /** A supplier's live purchases, oldest first (the order dues are settled in). */
    @Query("SELECT p FROM Purchase p WHERE p.deleted = false AND p.supplier.user_id = :supplierId "
            + "ORDER BY p.purchaseDate ASC, p.id ASC")
    List<Purchase> findActiveBySupplierOldestFirst(@Param("supplierId") String supplierId);

    /**
     * One row per supplier with live purchases:
     * [userId, firstName, lastName, mobile, totalPurchases, totalPaid, totalDue, dueInvoiceCount, purchaseCount, lastPurchaseDate].
     */
    @Query("SELECT u.user_id, u.firstName, u.lastName, u.mobile, "
            + "SUM(COALESCE(p.totalAmount, 0)), "
            + "SUM(COALESCE(p.paidAmount, 0)), "
            + "SUM(CASE WHEN COALESCE(p.totalAmount, 0) > COALESCE(p.paidAmount, 0) "
            + "THEN COALESCE(p.totalAmount, 0) - COALESCE(p.paidAmount, 0) ELSE 0 END), "
            + "SUM(CASE WHEN COALESCE(p.totalAmount, 0) > COALESCE(p.paidAmount, 0) THEN 1 ELSE 0 END), "
            + "COUNT(p), MAX(p.purchaseDate) "
            + "FROM Purchase p JOIN p.supplier u WHERE p.deleted = false "
            + "GROUP BY u.user_id, u.firstName, u.lastName, u.mobile")
    List<Object[]> supplierBalances();

    Page<Purchase> findByDeletedTrue(Pageable pageable);
}