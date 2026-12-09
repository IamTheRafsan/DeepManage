package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.SupplierPayment;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface SupplierPaymentRepository extends JpaRepository<SupplierPayment, Long> {

    List<SupplierPayment> findByDeletedFalseOrderByIdDesc();

    List<SupplierPayment> findByPurchaseIdAndDeletedFalse(Long purchaseId);

    /** Payments on a supplier's live purchases, oldest first. */
    @Query("SELECT sp FROM SupplierPayment sp WHERE sp.deleted = false AND sp.purchase.deleted = false "
            + "AND sp.purchase.supplier.user_id = :supplierId ORDER BY sp.paymentDate ASC, sp.id ASC")
    List<SupplierPayment> findActiveBySupplier(@Param("supplierId") String supplierId);

    /** [supplierId, latest payment date] for every supplier that has been paid. */
    @Query("SELECT sp.purchase.supplier.user_id, MAX(sp.paymentDate) FROM SupplierPayment sp "
            + "WHERE sp.deleted = false AND sp.purchase.deleted = false AND sp.purchase.supplier IS NOT NULL "
            + "GROUP BY sp.purchase.supplier.user_id")
    List<Object[]> lastPaymentDateBySupplier();
}
