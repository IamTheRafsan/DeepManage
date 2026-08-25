package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.PurchaseReturn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PurchaseReturnRepository extends JpaRepository<PurchaseReturn, Long> {

    boolean existsByReference(String reference);

    boolean existsByReferenceAndIdNot(String reference, Long id);

    List<PurchaseReturn> findByDeletedFalse();

    List<PurchaseReturn> findByDeletedFalseOrderByIdDesc();

    org.springframework.data.domain.Page<PurchaseReturn> findByDeletedTrue(org.springframework.data.domain.Pageable pageable);
}
