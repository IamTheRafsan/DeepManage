package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.TaxRate;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface TaxRateRepository extends JpaRepository<TaxRate, Long> {
    java.util.List<TaxRate> findByDeletedFalse();
    java.util.List<TaxRate> findByDeletedFalseOrderByIdDesc();
}
