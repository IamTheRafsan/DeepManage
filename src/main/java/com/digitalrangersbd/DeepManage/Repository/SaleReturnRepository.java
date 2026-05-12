package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.SaleReturn;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface SaleReturnRepository extends JpaRepository<SaleReturn, Long> {

    boolean existsByReference(String reference);

    List<SaleReturn> findByDeletedFalse();

    boolean existsByReferenceAndIdNot(String reference, Long id);
}