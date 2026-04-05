package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Sale;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;

public interface SaleRepository extends JpaRepository<Sale, Long> {

    boolean existsById(Long id);
    boolean existsByReference(String reference);

    List<Sale> findByDeletedFalse();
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
}
