package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.LedgerInvoiceDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPartyDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentRequestDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentResultDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerStatementDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierPaymentRequestDto;
import com.digitalrangersbd.DeepManage.Entity.Purchase;
import com.digitalrangersbd.DeepManage.Entity.SupplierPayment;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.ResourceNotFoundException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.PurchaseRepository;
import com.digitalrangersbd.DeepManage.Repository.SupplierPaymentRepository;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import com.digitalrangersbd.DeepManage.Util.LedgerCalculator;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * Supplier accounts: how much the shop owes each supplier, a statement with
 * running balance, and one payment that settles the oldest purchases first.
 */
@Service
@Transactional
public class SupplierLedgerService {

    private final PurchaseRepository purchaseRepository;
    private final SupplierPaymentRepository supplierPaymentRepository;
    private final SupplierPaymentService supplierPaymentService;
    private final UserRepository userRepository;
    private final RoleAuthorization roleAuthorization;

    public SupplierLedgerService(PurchaseRepository purchaseRepository,
                                 SupplierPaymentRepository supplierPaymentRepository,
                                 SupplierPaymentService supplierPaymentService,
                                 UserRepository userRepository,
                                 RoleAuthorization roleAuthorization) {
        this.purchaseRepository = purchaseRepository;
        this.supplierPaymentRepository = supplierPaymentRepository;
        this.supplierPaymentService = supplierPaymentService;
        this.userRepository = userRepository;
        this.roleAuthorization = roleAuthorization;
    }

    /** Every supplier with at least one purchase; those owed the most first. */
    @Transactional(readOnly = true)
    public List<LedgerPartyDto> getSuppliers() {
        requireView();
        Map<String, LocalDate> lastPayments =
                LedgerCalculator.toDateMap(supplierPaymentRepository.lastPaymentDateBySupplier());
        return purchaseRepository.supplierBalances().stream()
                .map(row -> LedgerCalculator.partyFromRow(row, lastPayments))
                .sorted(Comparator.comparing(LedgerPartyDto::getTotalDue).reversed()
                        .thenComparing(p -> p.getName() == null ? "" : p.getName().toLowerCase()))
                .toList();
    }

    @Transactional(readOnly = true)
    public LedgerStatementDto getStatement(String supplierId, LocalDate from, LocalDate to) {
        requireView();
        User supplier = findSupplier(supplierId);

        List<LedgerCalculator.Invoice> invoices = invoices(supplierId);
        List<SupplierPayment> paid = supplierPaymentRepository.findActiveBySupplier(supplierId);
        List<LedgerCalculator.Payment> payments = paid.stream()
                .map(p -> new LedgerCalculator.Payment(
                        p.getId(),
                        p.getPurchase().getId(),
                        p.getReference(),
                        p.getPaymentDate(),
                        p.getAmount(),
                        p.getPaymentType() != null ? p.getPaymentType().getName() : null))
                .toList();

        LocalDate lastPayment = paid.stream()
                .map(SupplierPayment::getPaymentDate)
                .filter(d -> d != null)
                .max(LocalDate::compareTo)
                .orElse(null);

        LedgerPartyDto party = LedgerCalculator.party(supplierId,
                LedgerCalculator.fullName(supplier.getFirstName(), supplier.getLastName()),
                supplier.getMobile(), invoices, lastPayment);
        return LedgerCalculator.statement(party, invoices, payments, from, to);
    }

    @Transactional(readOnly = true)
    public List<LedgerInvoiceDto> getDueInvoices(String supplierId) {
        requireView();
        findSupplier(supplierId);
        return invoices(supplierId).stream()
                .filter(i -> LedgerCalculator.due(i.total(), i.paid()).signum() > 0)
                .map(i -> new LedgerInvoiceDto(i.id(), i.reference(), i.date(),
                        LedgerCalculator.nz(i.total()), LedgerCalculator.nz(i.paid()),
                        LedgerCalculator.due(i.total(), i.paid())))
                .toList();
    }

    /**
     * Pay {@code amount} to a supplier, settling their oldest unpaid purchases
     * first. Rejected if it is more than the shop owes them in total.
     */
    public LedgerPaymentResultDto pay(String supplierId, LedgerPaymentRequestDto request) {
        supplierPaymentService.requirePay();
        findSupplier(supplierId);

        BigDecimal amount = request.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessValidationException("Payment amount must be greater than zero.");
        }

        List<Purchase> duePurchases = purchaseRepository.findActiveBySupplierOldestFirst(supplierId).stream()
                .filter(p -> LedgerCalculator.due(p.getTotalAmount(), p.getPaidAmount()).signum() > 0)
                .toList();
        BigDecimal totalDue = duePurchases.stream()
                .map(p -> LedgerCalculator.due(p.getTotalAmount(), p.getPaidAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalDue.signum() <= 0) {
            throw new BusinessValidationException("Nothing is due to this supplier.");
        }
        if (amount.compareTo(totalDue) > 0) {
            throw new BusinessValidationException(String.format(
                    "Payment amount (%.2f) is more than the total due (%.2f).", amount, totalDue));
        }

        String reference = request.getReference();
        reference = (reference == null || reference.isBlank())
                ? "SPAY-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 4).toUpperCase()
                : reference.trim();

        LedgerPaymentResultDto result = new LedgerPaymentResultDto();
        result.setReference(reference);

        BigDecimal remaining = amount;
        for (Purchase purchase : duePurchases) {
            if (remaining.signum() <= 0) break;
            BigDecimal due = LedgerCalculator.due(purchase.getTotalAmount(), purchase.getPaidAmount());
            BigDecimal portion = remaining.min(due);

            SupplierPaymentRequestDto one = new SupplierPaymentRequestDto();
            one.setPurchaseId(purchase.getId());
            one.setAmount(portion);
            one.setPaymentTypeId(request.getPaymentTypeId());
            one.setPaymentDate(request.getPaymentDate());
            one.setReference(reference);
            one.setNote(request.getNote());
            supplierPaymentService.create(one);

            remaining = remaining.subtract(portion);
            result.getAllocations().add(new LedgerPaymentResultDto.Allocation(
                    purchase.getId(), purchase.getReference(), portion, due.subtract(portion)));
        }

        result.setAmountApplied(amount.subtract(remaining));
        result.setRemainingDue(totalDue.subtract(result.getAmountApplied()));
        return result;
    }

    private List<LedgerCalculator.Invoice> invoices(String supplierId) {
        return purchaseRepository.findActiveBySupplierOldestFirst(supplierId).stream()
                .map(p -> new LedgerCalculator.Invoice(p.getId(), p.getReference(), p.getPurchaseDate(),
                        p.getTotalAmount(), p.getPaidAmount()))
                .toList();
    }

    private void requireView() {
        if (!roleAuthorization.hasViewPurchasePermission(UserContext.getUserId())) {
            throw new SecurityException("User does not have the permission to view purchase");
        }
    }

    private User findSupplier(String supplierId) {
        return userRepository.findById(supplierId)
                .orElseThrow(() -> new ResourceNotFoundException("Supplier not found"));
    }
}
