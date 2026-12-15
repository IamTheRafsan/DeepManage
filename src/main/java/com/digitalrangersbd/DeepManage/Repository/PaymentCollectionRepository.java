package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.PaymentCollection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentCollectionRepository extends JpaRepository<PaymentCollection, Long> {
    List<PaymentCollection> findByDeletedFalse();
    List<PaymentCollection> findBySaleIdAndDeletedFalse(Long saleId);

    /** Collections on a customer's live sales, oldest first. */
    @Query("SELECT pc FROM PaymentCollection pc WHERE pc.deleted = false AND pc.sale.deleted = false "
            + "AND pc.sale.customer.user_id = :customerId ORDER BY pc.collectionDate ASC, pc.id ASC")
    List<PaymentCollection> findActiveByCustomer(@Param("customerId") String customerId);

    /** [customerId, latest collection date] for every customer who has paid later. */
    @Query("SELECT pc.sale.customer.user_id, MAX(pc.collectionDate) FROM PaymentCollection pc "
            + "WHERE pc.deleted = false AND pc.sale.deleted = false AND pc.sale.customer IS NOT NULL "
            + "GROUP BY pc.sale.customer.user_id")
    List<Object[]> lastCollectionDateByCustomer();
}
