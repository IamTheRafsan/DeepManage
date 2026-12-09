package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Dto.CustomerReportDetailsDto;
import com.digitalrangersbd.DeepManage.Dto.CustomerReportSummaryDto;
import com.digitalrangersbd.DeepManage.Dto.DailySalesProjection;
import com.digitalrangersbd.DeepManage.Dto.PartyOptionDto;
import com.digitalrangersbd.DeepManage.Dto.RecentTransactionDto;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.math.BigDecimal;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    boolean existsById(Long id);
    boolean existsByReference(String reference);

    List<Sale> findByDeletedFalse();
    List<Sale> findByDeletedFalseOrderByIdDesc();
    List<Sale> findByDeletedFalseAndPaymentStatusNot(PaymentStatus paymentStatus);

    @Query("SELECT s FROM Sale s WHERE s.deleted = false AND (s.paymentStatus IN (com.digitalrangersbd.DeepManage.Enum.PaymentStatus.UNPAID, com.digitalrangersbd.DeepManage.Enum.PaymentStatus.PARTIAL) OR s.paymentStatus IS NULL OR (s.totalAmount - s.paidAmount) > 0)")
    List<Sale> findDueSales();

    Page<Sale> findByDeletedFalse(Pageable pageable);
    // By date range
    List<Sale> findByDeletedFalseAndSaleDateBetween(LocalDate startDate, LocalDate endDate);

    // By outlet
    List<Sale> findByDeletedFalseAndOutletId(Long outletId);

    // By customer
    @Query("SELECT s FROM Sale s WHERE s.customer.user_id = :customerId AND s.deleted = false")
    List<Sale> getActiveSalesByCustomer(@Param("customerId") String customerId);

    // By soldBy (salesperson)
    @Query("SELECT s FROM Sale s WHERE s.soldBy.user_id = :soldById AND s.deleted = false")
    List<Sale> getActiveSalesBySoldBy(@Param("soldById") String soldById);

    // By payment type
    List<Sale> findByDeletedFalseAndPaymentTypeId(Long paymentTypeId);

    // By product (through SaleItem join)
    @Query("SELECT DISTINCT s FROM Sale s JOIN s.saleItem si WHERE si.product.id = :productId AND s.deleted = false")
    List<Sale> findByDeletedFalseAndProductId(@Param("productId") Long productId);

    // date range + outlet
    List<Sale> findByDeletedFalseAndSaleDateBetweenAndOutletId(LocalDate startDate, LocalDate endDate, Long outletId);

    // date range + customer
    @Query("SELECT s FROM Sale s WHERE s.saleDate BETWEEN :startDate AND :endDate AND s.customer.user_id = :customerId AND s.deleted = false")
    List<Sale> getActiveSalesByDateRangeAndCustomer(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate, @Param("customerId") String customerId);

    // date range + soldBy
    @Query("SELECT s FROM Sale s WHERE s.saleDate BETWEEN :startDate AND :endDate AND s.soldBy.user_id = :soldById AND s.deleted = false")
    List<Sale> getActiveSalesByDateRangeAndSoldBy(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate, @Param("soldById") String soldById);

    // date range + payment type
    List<Sale> findByDeletedFalseAndSaleDateBetweenAndPaymentTypeId(LocalDate startDate, LocalDate endDate, Long paymentTypeId);

    // ---- Profit & Loss Report queries ----

    // Total revenue (all-time)
    @Query("""
        SELECT COALESCE(SUM(si.price * si.quantity), 0.0)
        FROM Sale s
        JOIN s.saleItem si
        WHERE s.deleted = false
    """)
    Double getTotalRevenue();

    // Total revenue by date range
    @Query("""
        SELECT COALESCE(SUM(si.price * si.quantity), 0.0)
        FROM Sale s
        JOIN s.saleItem si
        WHERE s.deleted = false
          AND s.saleDate BETWEEN :startDate AND :endDate
    """)
    Double getTotalRevenueByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Total revenue by outlet
    @Query("""
        SELECT COALESCE(SUM(si.price * si.quantity), 0.0)
        FROM Sale s
        JOIN s.saleItem si
        WHERE s.deleted = false
          AND s.outlet.id = :outletId
    """)
    Double getTotalRevenueByOutlet(@Param("outletId") Long outletId);

    // Total revenue by date range + outlet
    @Query("""
        SELECT COALESCE(SUM(si.price * si.quantity), 0.0)
        FROM Sale s
        JOIN s.saleItem si
        WHERE s.deleted = false
          AND s.saleDate BETWEEN :startDate AND :endDate
          AND s.outlet.id = :outletId
    """)
    Double getTotalRevenueByDateRangeAndOutlet(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId
    );

    // Count total sales
    long countByDeletedFalse();

    // Count sales by outlet
    long countByDeletedFalseAndOutletId(Long outletId);

    // Count sales by date range
    long countByDeletedFalseAndSaleDateBetween(LocalDate startDate, LocalDate endDate);

    // Count sales by date range + outlet
    long countByDeletedFalseAndSaleDateBetweenAndOutletId(LocalDate startDate, LocalDate endDate, Long outletId);

    // Outstanding receivables
    @Query("""
        SELECT COALESCE(SUM(s.totalAmount - s.paidAmount), 0)
        FROM Sale s
        WHERE s.deleted = false AND s.paymentStatus <> :paid
    """)
    BigDecimal getTotalSalesDue(@Param("paid") PaymentStatus paid);

    // COGS from snapshot, falling back to current product cost for pre-migration rows
    @Query("""
        SELECT COALESCE(SUM(COALESCE(si.costPriceAtSale, si.product.costPrice, 0) * si.quantity), 0)
        FROM Sale s JOIN s.saleItem si
        WHERE s.deleted = false AND s.saleDate BETWEEN :startDate AND :endDate
    """)
    BigDecimal getTotalCogsByDateRange(@Param("startDate") LocalDate startDate,
                                       @Param("endDate") LocalDate endDate);

    // ---- Dashboard queries ----

    // Gross sales per day over a date range (for the 7-day trend). Days with no sales
    // are simply absent from the result and densified to zero in DashboardService.
    @Query("""
        SELECT s.saleDate AS day, COALESCE(SUM(si.price * si.quantity), 0) AS total
        FROM Sale s
        JOIN s.saleItem si
        WHERE s.deleted = false
          AND s.saleDate BETWEEN :startDate AND :endDate
        GROUP BY s.saleDate
    """)
    List<DailySalesProjection> getDailySalesByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Most recent sales for the dashboard activity feed (limit via Pageable, e.g.
    // PageRequest.of(0, 5)). LEFT JOIN so walk-in sales with no customer are still included.
    @Query("""
        SELECT new com.digitalrangersbd.DeepManage.Dto.RecentTransactionDto(
            s.id,
            s.reference,
            CONCAT(
                COALESCE(c.firstName, ''),
                CASE WHEN c.lastName IS NOT NULL AND c.lastName <> '' THEN CONCAT(' ', c.lastName) ELSE '' END
            ),
            s.saleDate,
            s.totalAmount
        )
        FROM Sale s
        LEFT JOIN s.customer c
        WHERE s.deleted = false
        ORDER BY s.saleDate DESC, s.id DESC
    """)
    List<RecentTransactionDto> findRecentSales(Pageable pageable);

    //Filter UI for Sale Report
    @Query("""
        SELECT DISTINCT s
        FROM Sale s
        LEFT JOIN s.saleItem si
        WHERE s.deleted = false
          AND (:startDate IS NULL OR s.saleDate >= :startDate)
          AND (:endDate IS NULL OR s.saleDate <= :endDate)
          AND (:outletId IS NULL OR s.outlet.id = :outletId)
          AND (:customerId IS NULL OR s.customer.user_id = :customerId)
          AND (:soldById IS NULL OR s.soldBy.user_id = :soldById)
          AND (:productId IS NULL OR si.product.id = :productId)
          AND (:paymentTypeId IS NULL OR s.paymentType.id = :paymentTypeId)
          AND (:reference IS NULL OR LOWER(s.reference) LIKE LOWER(CONCAT('%', :reference, '%')))

    """)
    List<Sale> findSaleReportByFilters(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId,
            @Param("customerId") String customerId,
            @Param("soldById") String soldById,
            @Param("productId") Long productId,
            @Param("paymentTypeId") Long paymentTypeId,
            @Param("reference") String reference
    );

    //Customer Report
    @Query("""
    SELECT new com.digitalrangersbd.DeepManage.Dto.CustomerReportSummaryDto(
        c.user_id,
        TRIM(
            CONCAT(
                COALESCE(c.firstName, ''), 
                CONCAT(
                    ' ',
                    COALESCE(c.lastName, '')
                )
            )
        ),
        COUNT(s.id),
        COALESCE(SUM(s.totalAmount), 0.0)
    )
    FROM Sale s
    JOIN s.customer c
    WHERE s.deleted = false
      AND (:customerId IS NULL OR c.user_id = :customerId)
      AND (:outletId IS NULL OR s.outlet.id = :outletId)
      AND (:paymentTypeId IS NULL OR s.paymentType.id = :paymentTypeId)
      AND (:startDate IS NULL OR s.saleDate >= :startDate)
      AND (:endDate IS NULL OR s.saleDate <= :endDate)
    GROUP BY c.user_id, c.firstName, c.lastName
    ORDER BY COALESCE(SUM(s.totalAmount), 0.0) DESC
    """)
    List<CustomerReportSummaryDto> getCustomerReportSummary(
            @Param("customerId") String customerId,
            @Param("outletId") Long outletId,
            @Param("paymentTypeId") Long paymentTypeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
    SELECT new com.digitalrangersbd.DeepManage.Dto.CustomerReportDetailsDto(
        s.id,
        s.reference,
        s.saleDate,
        c.user_id,
        CONCAT(
            COALESCE(c.firstName, ''),
            CASE
                WHEN c.lastName IS NOT NULL AND c.lastName <> '' THEN CONCAT(' ', c.lastName)
                ELSE ''
            END
        ),
        o.id,
        o.name,
        pt.id,
        pt.name,
        s.totalAmount
    )
    FROM Sale s
    JOIN s.customer c
    LEFT JOIN s.outlet o
    LEFT JOIN s.paymentType pt
    WHERE s.deleted = false
      AND (:customerId IS NULL OR c.user_id = :customerId)
      AND (:outletId IS NULL OR o.id = :outletId)
      AND (:paymentTypeId IS NULL OR pt.id = :paymentTypeId)
      AND (:startDate IS NULL OR s.saleDate >= :startDate)
      AND (:endDate IS NULL OR s.saleDate <= :endDate)
    ORDER BY s.saleDate DESC
    """)
    List<CustomerReportDetailsDto> getCustomerReportDetails(
            @Param("customerId") String customerId,
            @Param("outletId") Long outletId,
            @Param("paymentTypeId") Long paymentTypeId,
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Distinct customers to populate the Customer Report party picker.
    // Derived from sales rather than the user list so the dropdown only offers
    // people who have actually bought something (and never suppliers/staff/admins).
    // Grouping — not DISTINCT on the CONCAT — so two customers who happen to share
    // a display name stay as separate options keyed by their id.
    @Query("""
        SELECT new com.digitalrangersbd.DeepManage.Dto.PartyOptionDto(
            c.user_id,
            CONCAT(
                COALESCE(c.firstName, ''),
                CASE WHEN c.lastName IS NOT NULL AND c.lastName <> '' THEN CONCAT(' ', c.lastName) ELSE '' END
            )
        )
        FROM Sale s
        JOIN s.customer c
        WHERE s.deleted = false
        GROUP BY c.user_id, c.firstName, c.lastName
        ORDER BY c.firstName, c.lastName
    """)
    List<PartyOptionDto> findDistinctSaleCustomers();

    // --- Customer ledger ---

    /** A customer's live sales, oldest first (the order dues are settled in). */
    @Query("SELECT s FROM Sale s WHERE s.deleted = false AND s.customer.user_id = :customerId "
            + "ORDER BY s.saleDate ASC, s.id ASC")
    List<Sale> findActiveByCustomerOldestFirst(@Param("customerId") String customerId);

    /**
     * One row per customer with live sales:
     * [userId, firstName, lastName, mobile, totalSales, totalPaid, totalDue, dueInvoiceCount, saleCount, lastSaleDate].
     * A sale's due is never negative — an over-paid sale counts as fully paid.
     */
    @Query("SELECT c.user_id, c.firstName, c.lastName, c.mobile, "
            + "SUM(COALESCE(s.totalAmount, 0)), "
            + "SUM(COALESCE(s.paidAmount, 0)), "
            + "SUM(CASE WHEN COALESCE(s.totalAmount, 0) > COALESCE(s.paidAmount, 0) "
            + "THEN COALESCE(s.totalAmount, 0) - COALESCE(s.paidAmount, 0) ELSE 0 END), "
            + "SUM(CASE WHEN COALESCE(s.totalAmount, 0) > COALESCE(s.paidAmount, 0) THEN 1 ELSE 0 END), "
            + "COUNT(s), MAX(s.saleDate) "
            + "FROM Sale s JOIN s.customer c WHERE s.deleted = false "
            + "GROUP BY c.user_id, c.firstName, c.lastName, c.mobile")
    List<Object[]> customerBalances();

    Page<Sale> findByDeletedTrue(Pageable pageable);
}
