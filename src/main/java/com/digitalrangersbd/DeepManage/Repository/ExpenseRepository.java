package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Expense;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface ExpenseRepository extends JpaRepository<Expense, Long> {
    @Override
    boolean existsById(Long id);
    List<Expense> findByDeletedFalse();
    List<Expense> findByDeletedFalseAndCreated_dateBetween(LocalDate startDate, LocalDate endDate);
    List<Expense> findByDeletedFalseAndOutletId(Long outletId);
    List<Expense> findByDeletedFalseAndWarehouseId(Long warehouseId);
    List<Expense> findByDeletedFalseAndCategoryId(Long categoryId);
    List<Expense> findByDeletedFalseAndPaymentTypeId(Long paymentTypeId);
    List<Expense> findByDeletedFalseAndStatus(PaymentStatus status);
    @Query("SELECT e FROM Expense e WHERE e.userId.user_id = :userId AND e.deleted = false")
    List<Expense> findActiveExpensesByUser(@Param("userId") String userId);
    List<Expense> findByDeletedFalseAndCreated_dateBetweenAndOutletId(LocalDate startDate, LocalDate endDate, Long outletId);
    List<Expense> findByDeletedFalseAndCreated_dateBetweenAndWarehouseId(LocalDate startDate, LocalDate endDate, Long warehouseId);
    List<Expense> findByDeletedFalseAndCreated_dateBetweenAndCategoryId(LocalDate startDate, LocalDate endDate, Long categoryId);
    List<Expense> findByDeletedFalseAndCreated_dateBetweenAndPaymentTypeId(LocalDate startDate, LocalDate endDate, Long paymentTypeId);
    List<Expense> findByDeletedFalseAndCreated_dateBetweenAndStatus(LocalDate startDate, LocalDate endDate, PaymentStatus status);
    @Query("SELECT e FROM Expense e WHERE e.created_date BETWEEN :startDate AND :endDate AND e.userId.user_id = :userId AND e.deleted = false")
    List<Expense> findActiveExpensesByDateRangeAndUser(@Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate, @Param("userId") String userId);
}
