package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.PaymentTypeDto;
import com.digitalrangersbd.DeepManage.Entity.PaymentType;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.DepositRepository;
import com.digitalrangersbd.DeepManage.Repository.ExpenseRepository;
import com.digitalrangersbd.DeepManage.Repository.PaymentTypeRepository;
import com.digitalrangersbd.DeepManage.Repository.PurchaseRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class PaymentTypeService {

    private final PaymentTypeRepository paymentTypeRepository;
    private final RoleAuthorization roleAuthorization;
    private final SaleRepository saleRepository;
    private final PurchaseRepository purchaseRepository;
    private final ExpenseRepository expenseRepository;
    private final DepositRepository depositRepository;

    public PaymentTypeService(PaymentTypeRepository paymentTypeRepository,
                              RoleAuthorization roleAuthorization,
                              SaleRepository saleRepository,
                              PurchaseRepository purchaseRepository,
                              ExpenseRepository expenseRepository,
                              DepositRepository depositRepository) {
        this.paymentTypeRepository = paymentTypeRepository;
        this.roleAuthorization = roleAuthorization;
        this.saleRepository = saleRepository;
        this.purchaseRepository = purchaseRepository;
        this.expenseRepository = expenseRepository;
        this.depositRepository = depositRepository;
    }

    //Create Payment Type
    public PaymentType createPaymentType(PaymentTypeDto dto) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasCreatePaymentTypePermission(userId)) {
            throw new SecurityException("User does not have permission to create payment type");
        }
        if (paymentTypeRepository.existsByName(dto.getName())) {
            throw new DuplicateResourceException(
                    "A payment type named '" + dto.getName() + "' already exists. Please use a different name."
            );
        }

        PaymentType paymentType = new PaymentType();
        paymentType.setName(dto.getName());
        paymentType.setCreated_date(LocalDate.now());
        paymentType.setCreated_time(LocalTime.now());
        paymentType.setUpdated_date(LocalDate.now());
        paymentType.setUpdated_time(LocalTime.now());
        paymentType.setCreated_by_id(userId);

        return paymentTypeRepository.save(paymentType);
    }

    //Get Payment types
    public List<PaymentType> getAllPaymentType() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewPaymentTypePermission(userId)) {
            throw new SecurityException("User does not have permission to view payment types");
        }
        return paymentTypeRepository.findByDeletedFalseOrderByIdDesc();
    }

    //Get Payment Type by id
    public Optional<PaymentType> getPaymentTypeById(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewPaymentTypePermission(userId)) {
            throw new SecurityException("User does not have permission to view payment type");
        }
        return paymentTypeRepository.findById(id);
    }

    //Update Payment Type
    public PaymentType updatePaymentType(Long id, PaymentTypeDto dto) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasUpdateSalePermission(userId)) {
            throw new SecurityException("User does not have permission to update payment type");
        }
        return paymentTypeRepository.findById(id)
                .map(paymentType -> {
                    if (dto.getName() != null) {
                        // Only check duplicate if name is actually changing
                        if (!dto.getName().equals(paymentType.getName()) &&
                                paymentTypeRepository.existsByName(dto.getName())) {
                            throw new DuplicateResourceException(
                                    "A payment type named '" + dto.getName() + "' already exists. Please use a different name."
                            );
                        }
                        paymentType.setName(dto.getName());
                    }
                    paymentType.setUpdated_date(LocalDate.now());
                    paymentType.setUpdated_time(LocalTime.now());
                    paymentType.setUpdated_by_id(userId);
                    return paymentTypeRepository.save(paymentType);
                })
                .orElseThrow(() -> new RuntimeException("Payment type not found with id " + id));
    }

    //Delete Payment Type
    public PaymentType deletePayment(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasDeletePaymentTypePermission(userId)) {
            throw new SecurityException("User does not have permission to delete payment type");
        }

        // Guard: prevent deletion if payment type is assigned to active records
        boolean usedInSales     = !saleRepository.findByDeletedFalseAndPaymentTypeId(id).isEmpty();
        boolean usedInPurchases = !purchaseRepository.findByDeletedFalseAndPaymentTypeId(id).isEmpty();
        boolean usedInExpenses  = !expenseRepository.findByDeletedFalseAndPaymentTypeId(id).isEmpty();
        boolean usedInDeposits  = !depositRepository.findByDeletedFalseAndPaymentTypeId(id).isEmpty();

        if (usedInSales || usedInPurchases || usedInExpenses || usedInDeposits) {
            List<String> usedIn = new java.util.ArrayList<>();
            if (usedInSales)     usedIn.add("sales");
            if (usedInPurchases) usedIn.add("purchases");
            if (usedInExpenses)  usedIn.add("expenses");
            if (usedInDeposits)  usedIn.add("deposits");
            throw new BusinessValidationException(
                    "Cannot delete this payment type because it is assigned to active " +
                    String.join(", ", usedIn) +
                    ". Please reassign or delete those records first."
            );
        }

        return paymentTypeRepository.findById(id)
                .map(paymentType -> {
                    paymentType.setDeleted(true);
                    paymentType.setDeletedById(userId);
                    paymentType.setDeletedDate(LocalDate.now());
                    paymentType.setDeletedTime(LocalTime.now());
                    return paymentTypeRepository.save(paymentType);
                })
                .orElseThrow(() -> new RuntimeException("Payment type not found with id " + id));
    }
}
