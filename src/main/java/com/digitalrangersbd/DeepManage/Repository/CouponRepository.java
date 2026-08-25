package com.digitalrangersbd.DeepManage.Repository;

import com.digitalrangersbd.DeepManage.Entity.Coupon;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface CouponRepository extends JpaRepository<Coupon, Long> {
    List<Coupon> findByDeletedFalse();
    List<Coupon> findByDeletedFalseOrderByIdDesc();
    Optional<Coupon> findByCodeAndDeletedFalse(String code);
    boolean existsByCodeAndDeletedFalse(String code);
}
