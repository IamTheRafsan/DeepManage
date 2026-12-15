package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.SupplierPaymentDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierPaymentRequestDto;
import com.digitalrangersbd.DeepManage.Entity.PaymentType;
import com.digitalrangersbd.DeepManage.Entity.Purchase;
import com.digitalrangersbd.DeepManage.Entity.SupplierPayment;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.ResourceNotFoundException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.PaymentTypeRepository;
import com.digitalrangersbd.DeepManage.Repository.PurchaseRepository;
import com.digitalrangersbd.DeepManage.Repository.SupplierPaymentRepository;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import com.digitalrangersbd.DeepManage.Util.LedgerCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

/**
 * Paying a supplier after a purchase was saved. Each payment raises the
 * purchase's paid amount (and status); deleting it lowers them again.
 */
@Service
@Transactional
public class SupplierPaymentService {

    private final SupplierPaymentRepository supplierPaymentRepository;
    private final PurchaseRepository purchaseRepository;
    private final PaymentTypeRepository paymentTypeRepository;
    private final UserRepository userRepository;
    private final RoleAuthorization roleAuthorization;

    public SupplierPaymentService(SupplierPaymentRepository supplierPaymentRepository,
                                  PurchaseRepository purchaseRepository,
                                  PaymentTypeRepository paymentTypeRepository,
                                  UserRepository userRepository,
                                  RoleAuthorization roleAuthorization) {
        this.supplierPaymentRepository = supplierPaymentRepository;
        this.purchaseRepository = purchaseRepository;
        this.paymentTypeRepository = paymentTypeRepository;
        this.userRepository = userRepository;
        this.roleAuthorization = roleAuthorization;
    }

    @Transactional(readOnly = true)
    public List<SupplierPaymentDto> getAll() {
        requireView();
        return supplierPaymentRepository.findByDeletedFalseOrderByIdDesc().stream().map(this::toDto).toList();
    }

    @Transactional(readOnly = true)
    public List<SupplierPaymentDto> getByPurchase(Long purchaseId) {
        requireView();
        return supplierPaymentRepository.findByPurchaseIdAndDeletedFalse(purchaseId).stream().map(this::toDto).toList();
    }

    public SupplierPaymentDto create(SupplierPaymentRequestDto dto) {
        requirePay();
        if (dto.getPurchaseId() == null) {
            throw new BusinessValidationException("Purchase is required.");
        }
        BigDecimal amount = dto.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessValidationException("Payment amount must be greater than zero.");
        }

        Purchase purchase = purchaseRepository.findById(dto.getPurchaseId())
                .orElseThrow(() -> new ResourceNotFoundException("Purchase not found"));
        if (purchase.isDeleted()) {
            throw new BusinessValidationException("Cannot record payment for a deleted purchase.");
        }

        BigDecimal total = LedgerCalculator.nz(purchase.getTotalAmount());
        BigDecimal paid = LedgerCalculator.nz(purchase.getPaidAmount());
        BigDecimal due = LedgerCalculator.due(total, paid);
        if (due.signum() <= 0) {
            throw new BusinessValidationException("This purchase is already fully paid.");
        }
        if (amount.compareTo(due) > 0) {
            throw new BusinessValidationException(String.format(
                    "Payment amount (%.2f) exceeds remaining due amount (%.2f).", amount, due));
        }

        PaymentType paymentType = null;
        if (dto.getPaymentTypeId() != null) {
            paymentType = paymentTypeRepository.findById(dto.getPaymentTypeId())
                    .orElseThrow(() -> new ResourceNotFoundException("Payment type not found"));
        }

        String userId = UserContext.getUserId();
        User recorder = userRepository.findById(userId).orElse(null);

        SupplierPayment payment = new SupplierPayment();
        payment.setPurchase(purchase);
        payment.setAmount(amount);
        payment.setPaymentType(paymentType);
        payment.setUser(recorder);
        payment.setNote(dto.getNote() != null && !dto.getNote().isBlank() ? dto.getNote().trim() : null);
        payment.setPaymentDate(dto.getPaymentDate() != null ? dto.getPaymentDate() : LocalDate.now());
        String ref = dto.getReference();
        payment.setReference(ref == null || ref.isBlank()
                ? "SPAY-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase()
                : ref.trim());
        payment.setCreated_date(LocalDate.now());
        payment.setCreated_time(LocalTime.now());
        payment.setCreated_by_id(userId);
        SupplierPayment saved = supplierPaymentRepository.save(payment);

        BigDecimal newPaid = paid.add(amount);
        purchase.setPaidAmount(newPaid);
        purchase.setPaymentStatus(newPaid.compareTo(total) >= 0 ? PaymentStatus.PAID : PaymentStatus.PARTIAL);
        touch(purchase, userId);
        purchaseRepository.save(purchase);

        return toDto(saved);
    }

    public SupplierPaymentDto delete(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasUpdatePurchasePermission(userId)
                && !roleAuthorization.hasDeletePurchasePermission(userId)) {
            throw new SecurityException("User does not have the permission to delete supplier payments");
        }

        SupplierPayment payment = supplierPaymentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier payment not found"));
        if (payment.isDeleted()) {
            throw new BusinessValidationException("Supplier payment is already deleted");
        }

        Purchase purchase = payment.getPurchase();
        if (purchase != null) {
            BigDecimal total = LedgerCalculator.nz(purchase.getTotalAmount());
            BigDecimal newPaid = LedgerCalculator.nz(purchase.getPaidAmount()).subtract(LedgerCalculator.nz(payment.getAmount()));
            if (newPaid.signum() < 0) newPaid = BigDecimal.ZERO;
            purchase.setPaidAmount(newPaid);
            if (newPaid.signum() == 0) {
                purchase.setPaymentStatus(PaymentStatus.UNPAID);
            } else if (newPaid.compareTo(total) >= 0) {
                purchase.setPaymentStatus(PaymentStatus.PAID);
            } else {
                purchase.setPaymentStatus(PaymentStatus.PARTIAL);
            }
            touch(purchase, userId);
            purchaseRepository.save(purchase);
        }

        payment.setDeleted(true);
        payment.setDeletedById(userId);
        payment.setDeletedDate(LocalDate.now());
        payment.setDeletedTime(LocalTime.now());
        return toDto(supplierPaymentRepository.save(payment));
    }

    private void touch(Purchase purchase, String userId) {
        purchase.setUpdated_date(LocalDate.now());
        purchase.setUpdated_time(LocalTime.now());
        purchase.setUpdated_by_id(userId);
    }

    private void requireView() {
        if (!roleAuthorization.hasViewPurchasePermission(UserContext.getUserId())) {
            throw new SecurityException("User does not have the permission to view purchase");
        }
    }

    void requirePay() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasCreatePurchasePermission(userId)
                && !roleAuthorization.hasUpdatePurchasePermission(userId)) {
            throw new SecurityException("User does not have the permission to pay suppliers");
        }
    }

    SupplierPaymentDto toDto(SupplierPayment p) {
        SupplierPaymentDto dto = new SupplierPaymentDto();
        dto.setId(p.getId());
        dto.setReference(p.getReference());
        dto.setPaymentDate(p.getPaymentDate());
        dto.setAmount(p.getAmount());
        dto.setNote(p.getNote());
        dto.setDeleted(p.isDeleted());

        Purchase purchase = p.getPurchase();
        if (purchase != null) {
            dto.setPurchaseId(purchase.getId());
            dto.setPurchaseReference(purchase.getReference());
            BigDecimal total = LedgerCalculator.nz(purchase.getTotalAmount());
            BigDecimal paid = LedgerCalculator.nz(purchase.getPaidAmount());
            dto.setPurchaseTotalAmount(total);
            dto.setPurchasePaidAmount(paid);
            dto.setPurchaseDueAmount(LedgerCalculator.due(total, paid));
            if (purchase.getSupplier() != null) {
                dto.setSupplierId(purchase.getSupplier().getUser_id());
                dto.setSupplierName(LedgerCalculator.fullName(
                        purchase.getSupplier().getFirstName(), purchase.getSupplier().getLastName()));
            }
        }
        if (p.getPaymentType() != null) {
            dto.setPaymentTypeId(p.getPaymentType().getId());
            dto.setPaymentTypeName(p.getPaymentType().getName());
        }
        if (p.getUser() != null) {
            dto.setUserId(p.getUser().getUser_id());
            dto.setUserName(LedgerCalculator.fullName(p.getUser().getFirstName(), p.getUser().getLastName()));
        }
        if (p.getCreated_date() != null) dto.setCreated_date(p.getCreated_date().toString());
        if (p.getCreated_time() != null) dto.setCreated_time(p.getCreated_time().toString());
        return dto;
    }
}
