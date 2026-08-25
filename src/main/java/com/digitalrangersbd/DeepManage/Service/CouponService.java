package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Entity.Coupon;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.CouponRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class CouponService {

    private final CouponRepository couponRepository;

    public CouponService(CouponRepository couponRepository) {
        this.couponRepository = couponRepository;
    }

    public List<Coupon> getAllCoupons() {
        return couponRepository.findByDeletedFalseOrderByIdDesc();
    }

    public Optional<Coupon> getCouponById(Long id) {
        return couponRepository.findById(id).filter(c -> !c.isDeleted());
    }

    public Coupon createCoupon(Coupon coupon) {
        if (coupon.getCode() == null || coupon.getCode().trim().isEmpty()) {
            throw new IllegalArgumentException("Coupon code is required.");
        }
        if (couponRepository.existsByCodeAndDeletedFalse(coupon.getCode().trim().toUpperCase())) {
            throw new IllegalArgumentException("Coupon code '" + coupon.getCode() + "' already exists.");
        }
        if (coupon.getDiscountValue() == null || coupon.getDiscountValue().compareTo(BigDecimal.ZERO) <= 0) {
            throw new IllegalArgumentException("Discount value must be greater than zero.");
        }

        String userId = UserContext.getUserId();
        coupon.setCode(coupon.getCode().trim().toUpperCase());
        coupon.setCreated_date(LocalDate.now());
        coupon.setCreated_time(LocalTime.now());
        coupon.setCreated_by_id(userId);
        coupon.setUpdated_date(LocalDate.now());
        coupon.setUpdated_time(LocalTime.now());
        if (coupon.getStatus() == null) {
            coupon.setStatus("ACTIVE");
        }
        if (coupon.getCurrentUses() == null) {
            coupon.setCurrentUses(0);
        }
        return couponRepository.save(coupon);
    }

    public Coupon updateCoupon(Long id, Coupon updatedCoupon) {
        String userId = UserContext.getUserId();
        return couponRepository.findById(id)
                .map(coupon -> {
                    if (updatedCoupon.getCode() != null && !updatedCoupon.getCode().trim().equalsIgnoreCase(coupon.getCode())) {
                        String newCode = updatedCoupon.getCode().trim().toUpperCase();
                        if (couponRepository.existsByCodeAndDeletedFalse(newCode)) {
                            throw new IllegalArgumentException("Coupon code '" + newCode + "' already exists.");
                        }
                        coupon.setCode(newCode);
                    }
                    if (updatedCoupon.getDiscountType() != null) coupon.setDiscountType(updatedCoupon.getDiscountType());
                    if (updatedCoupon.getDiscountValue() != null) {
                        if (updatedCoupon.getDiscountValue().compareTo(BigDecimal.ZERO) <= 0) {
                            throw new IllegalArgumentException("Discount value must be greater than zero.");
                        }
                        coupon.setDiscountValue(updatedCoupon.getDiscountValue());
                    }
                    if (updatedCoupon.getExpiryDate() != null) coupon.setExpiryDate(updatedCoupon.getExpiryDate());
                    if (updatedCoupon.getMaxUses() != null) coupon.setMaxUses(updatedCoupon.getMaxUses());
                    if (updatedCoupon.getStatus() != null) coupon.setStatus(updatedCoupon.getStatus());

                    coupon.setUpdated_date(LocalDate.now());
                    coupon.setUpdated_time(LocalTime.now());
                    coupon.setUpdated_by_id(userId);
                    return couponRepository.save(coupon);
                })
                .orElseThrow(() -> new RuntimeException("Coupon not found with id " + id));
    }

    public Coupon deleteCoupon(Long id) {
        String userId = UserContext.getUserId();
        return couponRepository.findById(id)
                .map(coupon -> {
                    coupon.setDeleted(true);
                    coupon.setDeletedById(userId);
                    coupon.setDeletedDate(LocalDate.now());
                    coupon.setDeletedTime(LocalTime.now());
                    return couponRepository.save(coupon);
                })
                .orElseThrow(() -> new RuntimeException("Coupon not found with id " + id));
    }

    public Coupon validateCoupon(String code) {
        if (code == null || code.trim().isEmpty()) {
            throw new IllegalArgumentException("Coupon code is required.");
        }
        Coupon coupon = couponRepository.findByCodeAndDeletedFalse(code.trim().toUpperCase())
                .orElseThrow(() -> new IllegalArgumentException("Invalid coupon code."));

        if (!"ACTIVE".equalsIgnoreCase(coupon.getStatus())) {
            throw new IllegalArgumentException("Coupon is inactive.");
        }
        if (coupon.getExpiryDate() != null && coupon.getExpiryDate().isBefore(LocalDate.now())) {
            throw new IllegalArgumentException("Coupon has expired.");
        }
        if (coupon.getMaxUses() != null && coupon.getCurrentUses() != null && coupon.getCurrentUses() >= coupon.getMaxUses()) {
            throw new IllegalArgumentException("Coupon usage limit reached.");
        }
        return coupon;
    }
}
