package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Expense;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    @Override
    boolean existsById(Long id);

    List<Expense> findByDeletedFalse();
    List<Expense> findByDeletedFalseOrderByIdDesc();
    List<Expense> findByDeletedFalseAndOutletId(Long outletId);
    List<Expense> findByDeletedFalseAndWarehouseId(Long warehouseId);
    List<Expense> findByDeletedFalseAndCategoryId(Long categoryId);
    List<Expense> findByDeletedFalseAndPaymentTypeId(Long paymentTypeId);
    List<Expense> findByDeletedFalseAndStatus(PaymentStatus status);

    @Query("SELECT CASE WHEN COUNT(e) > 0 THEN true ELSE false END FROM Expense e WHERE e.category.id = :categoryId AND e.deleted = false")
    boolean existsByCategoryIdAndDeletedFalse(@Param("categoryId") Long categoryId);

    //Query with filters
    @Query("SELECT DISTINCT e FROM Expense e " +
            "LEFT JOIN FETCH e.outlet " +
            "LEFT JOIN FETCH e.warehouse " +
            "LEFT JOIN FETCH e.category " +
            "LEFT JOIN FETCH e.paymentType " +
            "LEFT JOIN FETCH e.userId " +
            "WHERE e.deleted = false " +
            "AND (:startDate IS NULL OR e.created_date >= :startDate) " +
            "AND (:endDate IS NULL OR e.created_date <= :endDate) " +
            "AND (:outletId IS NULL OR e.outlet.id = :outletId) " +
            "AND (:warehouseId IS NULL OR e.warehouse.id = :warehouseId) " +
            "AND (:categoryId IS NULL OR e.category.id = :categoryId) " +
            "AND (:paymentTypeId IS NULL OR e.paymentType.id = :paymentTypeId) " +
            "AND (:paymentStatus IS NULL OR e.status = :paymentStatus) " +
            "AND (:userId IS NULL OR e.userId.user_id = :userId) " +
            "AND (:reference IS NULL OR LOWER(e.name) LIKE LOWER(CONCAT('%', :reference, '%'))) " +
            "ORDER BY e.created_date DESC, e.id DESC")
    List<Expense> findExpenseReportByFilters(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId,
            @Param("warehouseId") Long warehouseId,
            @Param("categoryId") Long categoryId,
            @Param("paymentTypeId") Long paymentTypeId,
            @Param("paymentStatus") PaymentStatus paymentStatus,
            @Param("userId") String userId,
            @Param("reference") String reference
    );


    @Query("""
        SELECT e FROM Expense e
        WHERE e.userId.user_id = :userId
          AND e.deleted = false
    """)
    List<Expense> findActiveExpensesByUser(@Param("userId") String userId);

    @Query("""
        SELECT e FROM Expense e
        WHERE e.deleted = false
          AND e.created_date BETWEEN :startDate AND :endDate
    """)
    List<Expense> findActiveExpensesByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    @Query("""
        SELECT e FROM Expense e
        WHERE e.deleted = false
          AND e.created_date BETWEEN :startDate AND :endDate
          AND e.outlet.id = :outletId
    """)
    List<Expense> findActiveExpensesByDateRangeAndOutlet(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId
    );

    @Query("""
        SELECT e FROM Expense e
        WHERE e.deleted = false
          AND e.created_date BETWEEN :startDate AND :endDate
          AND e.warehouse.id = :warehouseId
    """)
    List<Expense> findActiveExpensesByDateRangeAndWarehouse(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("warehouseId") Long warehouseId
    );

    @Query("""
        SELECT e FROM Expense e
        WHERE e.deleted = false
          AND e.created_date BETWEEN :startDate AND :endDate
          AND e.category.id = :categoryId
    """)
    List<Expense> findActiveExpensesByDateRangeAndCategory(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("categoryId") Long categoryId
    );

    @Query("""
        SELECT e FROM Expense e
        WHERE e.deleted = false
          AND e.created_date BETWEEN :startDate AND :endDate
          AND e.paymentType.id = :paymentTypeId
    """)
    List<Expense> findActiveExpensesByDateRangeAndPaymentType(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("paymentTypeId") Long paymentTypeId
    );

    @Query("""
        SELECT e FROM Expense e
        WHERE e.deleted = false
          AND e.created_date BETWEEN :startDate AND :endDate
          AND e.status = :status
    """)
    List<Expense> findActiveExpensesByDateRangeAndStatus(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("status") PaymentStatus status
    );

    @Query("""
        SELECT e FROM Expense e
        WHERE e.created_date BETWEEN :startDate AND :endDate
          AND e.userId.user_id = :userId
          AND e.deleted = false
    """)
    List<Expense> findActiveExpensesByDateRangeAndUser(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("userId") String userId
    );

    // ---- Profit & Loss Report queries ----

    // Total expense amount (all-time)
    @Query("""
        SELECT COALESCE(SUM(e.amount), 0.0)
        FROM Expense e
        WHERE e.deleted = false
    """)
    Double getTotalExpenseAmount();

    // Total expense amount by date range
    @Query("""
        SELECT COALESCE(SUM(e.amount), 0.0)
        FROM Expense e
        WHERE e.deleted = false
          AND e.created_date BETWEEN :startDate AND :endDate
    """)
    Double getTotalExpenseAmountByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Total expense amount by outlet
    @Query("""
        SELECT COALESCE(SUM(e.amount), 0.0)
        FROM Expense e
        WHERE e.deleted = false
          AND e.outlet.id = :outletId
    """)
    Double getTotalExpenseAmountByOutlet(@Param("outletId") Long outletId);

    // Total expense amount by date range + outlet
    @Query("""
        SELECT COALESCE(SUM(e.amount), 0.0)
        FROM Expense e
        WHERE e.deleted = false
          AND e.created_date BETWEEN :startDate AND :endDate
          AND e.outlet.id = :outletId
    """)
    Double getTotalExpenseAmountByDateRangeAndOutlet(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId
    );

    // Count expenses by outlet
    long countByDeletedFalseAndOutletId(Long outletId);

    // Count expenses by date range
    @Query("SELECT COUNT(e) FROM Expense e WHERE e.deleted = false AND e.created_date BETWEEN :startDate AND :endDate")
    long countActiveExpensesByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Count expenses by date range + outlet
    @Query("SELECT COUNT(e) FROM Expense e WHERE e.deleted = false AND e.created_date BETWEEN :startDate AND :endDate AND e.outlet.id = :outletId")
    long countActiveExpensesByDateRangeAndOutlet(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId
    );


    Page<Expense> findByDeletedTrue(Pageable pageable);
}
