package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.LedgerInvoiceDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPartyDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentRequestDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentResultDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerStatementDto;
import com.digitalrangersbd.DeepManage.Dto.PaymentCollectionRequestDto;
import com.digitalrangersbd.DeepManage.Entity.PaymentCollection;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.ResourceNotFoundException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.PaymentCollectionRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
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
 * Customer accounts ("baki khata"): how much each customer owes across all
 * their sales, a statement with running balance, and taking one payment that
 * settles their oldest unpaid sales first.
 *
 * <p>Built entirely on the existing sale and payment-collection records — a
 * ledger payment is saved as ordinary payment collections (one per sale it
 * touches, sharing one reference), so every existing screen and report keeps
 * seeing the same numbers.
 */
@Service
@Transactional
public class CustomerLedgerService {

    private final SaleRepository saleRepository;
    private final PaymentCollectionRepository paymentCollectionRepository;
    private final PaymentCollectionService paymentCollectionService;
    private final UserRepository userRepository;
    private final RoleAuthorization roleAuthorization;

    public CustomerLedgerService(SaleRepository saleRepository,
                                 PaymentCollectionRepository paymentCollectionRepository,
                                 PaymentCollectionService paymentCollectionService,
                                 UserRepository userRepository,
                                 RoleAuthorization roleAuthorization) {
        this.saleRepository = saleRepository;
        this.paymentCollectionRepository = paymentCollectionRepository;
        this.paymentCollectionService = paymentCollectionService;
        this.userRepository = userRepository;
        this.roleAuthorization = roleAuthorization;
    }

    /** Every customer with at least one sale; those who owe the most first. */
    @Transactional(readOnly = true)
    public List<LedgerPartyDto> getCustomers() {
        requireView();
        Map<String, LocalDate> lastPayments =
                LedgerCalculator.toDateMap(paymentCollectionRepository.lastCollectionDateByCustomer());
        return saleRepository.customerBalances().stream()
                .map(row -> LedgerCalculator.partyFromRow(row, lastPayments))
                .sorted(Comparator.comparing(LedgerPartyDto::getTotalDue).reversed()
                        .thenComparing(p -> p.getName() == null ? "" : p.getName().toLowerCase()))
                .toList();
    }

    @Transactional(readOnly = true)
    public LedgerStatementDto getStatement(String customerId, LocalDate from, LocalDate to) {
        requireView();
        User customer = findCustomer(customerId);

        List<LedgerCalculator.Invoice> invoices = invoices(customerId);
        List<PaymentCollection> collections = paymentCollectionRepository.findActiveByCustomer(customerId);
        List<LedgerCalculator.Payment> payments = collections.stream()
                .map(c -> new LedgerCalculator.Payment(
                        c.getId(),
                        c.getSale().getId(),
                        c.getReference(),
                        c.getCollectionDate(),
                        c.getAmount(),
                        c.getPaymentType() != null ? c.getPaymentType().getName() : null))
                .toList();

        LocalDate lastPayment = collections.stream()
                .map(PaymentCollection::getCollectionDate)
                .filter(d -> d != null)
                .max(LocalDate::compareTo)
                .orElse(null);

        LedgerPartyDto party = LedgerCalculator.party(customerId,
                LedgerCalculator.fullName(customer.getFirstName(), customer.getLastName()),
                customer.getMobile(), invoices, lastPayment);
        return LedgerCalculator.statement(party, invoices, payments, from, to);
    }

    /**
     * Take {@code amount} from a customer and settle their unpaid sales,
     * oldest first. Rejected if it is more than they owe in total.
     */
    public LedgerPaymentResultDto collect(String customerId, LedgerPaymentRequestDto request) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasCreateSalePermission(userId) && !roleAuthorization.hasUpdateSalePermission(userId)) {
            throw new SecurityException("User does not have the permission to collect payments");
        }
        findCustomer(customerId);

        BigDecimal amount = request.getAmount();
        if (amount == null || amount.signum() <= 0) {
            throw new BusinessValidationException("Payment amount must be greater than zero.");
        }

        List<Sale> dueSales = saleRepository.findActiveByCustomerOldestFirst(customerId).stream()
                .filter(s -> LedgerCalculator.due(s.getTotalAmount(), s.getPaidAmount()).signum() > 0)
                .toList();
        BigDecimal totalDue = dueSales.stream()
                .map(s -> LedgerCalculator.due(s.getTotalAmount(), s.getPaidAmount()))
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        if (totalDue.signum() <= 0) {
            throw new BusinessValidationException("This customer has nothing due.");
        }
        if (amount.compareTo(totalDue) > 0) {
            throw new BusinessValidationException(String.format(
                    "Payment amount (%.2f) is more than the total due (%.2f).", amount, totalDue));
        }

        String reference = request.getReference();
        if (reference == null || reference.trim().isEmpty()) {
            reference = "PAY-" + System.currentTimeMillis() + "-"
                    + UUID.randomUUID().toString().substring(0, 4).toUpperCase();
        } else {
            reference = reference.trim();
        }

        LedgerPaymentResultDto result = new LedgerPaymentResultDto();
        result.setReference(reference);

        BigDecimal remaining = amount;
        for (Sale sale : dueSales) {
            if (remaining.signum() <= 0) break;
            BigDecimal due = LedgerCalculator.due(sale.getTotalAmount(), sale.getPaidAmount());
            BigDecimal portion = remaining.min(due);

            PaymentCollectionRequestDto one = new PaymentCollectionRequestDto();
            one.setSaleId(sale.getId());
            one.setAmount(portion);
            one.setPaymentTypeId(request.getPaymentTypeId());
            one.setCollectionDate(request.getPaymentDate());
            one.setReference(reference);
            try {
                paymentCollectionService.createPaymentCollection(one);
            } catch (IllegalArgumentException e) {
                throw new BusinessValidationException(e.getMessage());
            }

            remaining = remaining.subtract(portion);
            result.getAllocations().add(new LedgerPaymentResultDto.Allocation(
                    sale.getId(), sale.getReference(), portion, due.subtract(portion)));
        }

        result.setAmountApplied(amount.subtract(remaining));
        result.setRemainingDue(totalDue.subtract(result.getAmountApplied()));
        return result;
    }

    /** The customer's unpaid sales, oldest first. */
    @Transactional(readOnly = true)
    public List<LedgerInvoiceDto> getDueInvoices(String customerId) {
        requireView();
        findCustomer(customerId);
        return invoices(customerId).stream()
                .filter(i -> LedgerCalculator.due(i.total(), i.paid()).signum() > 0)
                .map(i -> new LedgerInvoiceDto(i.id(), i.reference(), i.date(),
                        LedgerCalculator.nz(i.total()), LedgerCalculator.nz(i.paid()),
                        LedgerCalculator.due(i.total(), i.paid())))
                .toList();
    }

    private List<LedgerCalculator.Invoice> invoices(String customerId) {
        return saleRepository.findActiveByCustomerOldestFirst(customerId).stream()
                .map(s -> new LedgerCalculator.Invoice(s.getId(), s.getReference(), s.getSaleDate(),
                        s.getTotalAmount(), s.getPaidAmount()))
                .toList();
    }

    private void requireView() {
        if (!roleAuthorization.hasViewSalePermission(UserContext.getUserId())) {
            throw new SecurityException("User does not have the permission to view sale");
        }
    }

    private User findCustomer(String customerId) {
        return userRepository.findById(customerId)
                .orElseThrow(() -> new ResourceNotFoundException("Customer not found"));
    }
}
