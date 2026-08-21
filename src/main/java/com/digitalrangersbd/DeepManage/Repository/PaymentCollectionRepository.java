package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.PaymentCollection;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;

@Repository
public interface PaymentCollectionRepository extends JpaRepository<PaymentCollection, Long> {
    List<PaymentCollection> findByDeletedFalse();
    List<PaymentCollection> findBySaleIdAndDeletedFalse(Long saleId);
}
