package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.PaymentType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PaymentTypeRepository extends JpaRepository<PaymentType, Long> {

    boolean existsById(Long id);
    boolean existsByName(String name);

    List<PaymentType> findByDeletedFalse();


    Page<PaymentType> findByDeletedTrue(Pageable pageable);
}
