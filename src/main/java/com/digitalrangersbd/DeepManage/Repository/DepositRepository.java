package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Deposit;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface DepositRepository extends JpaRepository<Deposit, Long> {
    boolean existsById(Long id);

    List<Deposit> findByDeletedFalse();
    List<Deposit> findByDeletedFalseOrderByIdDesc();

    @Query("SELECT CASE WHEN COUNT(d) > 0 THEN true ELSE false END FROM Deposit d WHERE d.category.id = :categoryId AND d.deleted = false")
    boolean existsByCategoryIdAndDeletedFalse(@Param("categoryId") Long categoryId);

    List<Deposit> findByDeletedFalseAndPaymentTypeId(Long paymentTypeId);

    // ---- Profit & Loss Report queries ----

    // Total deposit amount (all-time)
    @Query("""
        SELECT COALESCE(SUM(d.amount), 0.0)
        FROM Deposit d
        WHERE d.deleted = false
    """)
    Double getTotalDepositAmount();

    // Total deposit amount by date range
    @Query("""
        SELECT COALESCE(SUM(d.amount), 0.0)
        FROM Deposit d
        WHERE d.deleted = false
          AND d.created_date BETWEEN :startDate AND :endDate
    """)
    Double getTotalDepositAmountByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Total deposit amount by outlet
    @Query("""
        SELECT COALESCE(SUM(d.amount), 0.0)
        FROM Deposit d
        WHERE d.deleted = false
          AND d.outlet.id = :outletId
    """)
    Double getTotalDepositAmountByOutlet(@Param("outletId") Long outletId);

    // Total deposit amount by date range + outlet
    @Query("""
        SELECT COALESCE(SUM(d.amount), 0.0)
        FROM Deposit d
        WHERE d.deleted = false
          AND d.created_date BETWEEN :startDate AND :endDate
          AND d.outlet.id = :outletId
    """)
    Double getTotalDepositAmountByDateRangeAndOutlet(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId
    );

    // Count deposits (all-time)
    long countByDeletedFalse();

    // Count deposits by outlet
    long countByDeletedFalseAndOutletId(Long outletId);

    // Count deposits by date range
    @Query("SELECT COUNT(d) FROM Deposit d WHERE d.deleted = false AND d.created_date BETWEEN :startDate AND :endDate")
    long countActiveDepositsByDateRange(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate
    );

    // Count deposits by date range + outlet
    @Query("SELECT COUNT(d) FROM Deposit d WHERE d.deleted = false AND d.created_date BETWEEN :startDate AND :endDate AND d.outlet.id = :outletId")
    long countActiveDepositsByDateRangeAndOutlet(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId
    );

    // Add this method to DepositRepository
    @Query("""
    SELECT DISTINCT d
    FROM Deposit d
    WHERE d.deleted = false
      AND (:startDate IS NULL OR d.created_date >= :startDate)
      AND (:endDate IS NULL OR d.created_date <= :endDate)
      AND (:outletId IS NULL OR d.outlet.id = :outletId)
      AND (:categoryId IS NULL OR d.category.id = :categoryId)
""")
    List<Deposit> findDepositReportByFilters(
            @Param("startDate") LocalDate startDate,
            @Param("endDate") LocalDate endDate,
            @Param("outletId") Long outletId,
            @Param("categoryId") Long categoryId
    );
}
