package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerEntryDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPartyDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentRequestDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentResultDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerStatementDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Entity.Purchase;
import com.digitalrangersbd.DeepManage.Entity.Sale;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Enum.Gender;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import com.digitalrangersbd.DeepManage.Enum.UserType;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.PurchaseRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import com.digitalrangersbd.DeepManage.Repository.SupplierPaymentRepository;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import com.digitalrangersbd.DeepManage.Service.CustomerLedgerService;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import com.digitalrangersbd.DeepManage.Service.SupplierLedgerService;
import com.digitalrangersbd.DeepManage.Service.SupplierPaymentService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/** Customer and supplier ledgers: totals, oldest-first settlement, statements. */
@SpringBootTest
@ActiveProfiles("test")
class LedgerTest {

    @Autowired RegistrationService registrationService;
    @Autowired JwtService jwtService;
    @Autowired UserRepository userRepository;
    @Autowired SaleRepository saleRepository;
    @Autowired PurchaseRepository purchaseRepository;
    @Autowired SupplierPaymentRepository supplierPaymentRepository;
    @Autowired CustomerLedgerService customerLedgerService;
    @Autowired SupplierLedgerService supplierLedgerService;
    @Autowired SupplierPaymentService supplierPaymentService;

    @AfterEach
    void tearDown() {
        TenantContext.clear();
        UserContext.clear();
    }

    private record Owner(String tenantId, String userId) {}

    private Owner registerBusiness() {
        RegisterDto dto = new RegisterDto();
        dto.setEmail("ledger-owner-" + UUID.randomUUID() + "@test.com");
        dto.setPassword("OwnerPass1");
        dto.setDisplayName("Ledger Owner");
        dto.setBusinessName("Ledger Shop " + UUID.randomUUID());
        // Registration requires a unique phone number.
        dto.setPhoneNumber("017" + String.format("%08d", (long) (Math.random() * 100_000_000L)));
        AuthResponseDto response = registrationService.register(dto);
        String token = response.accessToken();
        return new Owner(jwtService.extractTenantId(token), jwtService.extractUserId(token));
    }

    @Test
    void customerDuesAreSettledOldestFirst() {
        Owner owner = registerBusiness();
        UserContext.setUserId(owner.userId());
        TenantContext.runAs(owner.tenantId(), () -> {
            User karim = userRepository.saveAndFlush(party("Karim", UserType.CUSTOMER));
            Sale s1 = saleRepository.saveAndFlush(sale(karim, "S-1", "2026-01-01", 1000, 400));
            Sale s2 = saleRepository.saveAndFlush(sale(karim, "S-2", "2026-01-05", 500, 0));
            saleRepository.saveAndFlush(sale(karim, "S-3", "2026-01-10", 300, 300));
            // Cash tendered recorded as paid: counts as exactly paid, not a credit.
            saleRepository.saveAndFlush(sale(karim, "S-4", "2026-01-12", 200, 250));

            List<LedgerPartyDto> customers = customerLedgerService.getCustomers();
            assertThat(customers).hasSize(1);
            LedgerPartyDto row = customers.get(0);
            assertThat(row.getName()).isEqualTo("Karim");
            assertThat(row.getTotalDue()).isEqualByComparingTo("1100");
            assertThat(row.getDueInvoiceCount()).isEqualTo(2);
            assertThat(row.getInvoiceCount()).isEqualTo(4);

            LedgerStatementDto before = customerLedgerService.getStatement(karim.getUser_id(), null, null);
            assertThat(before.getClosingBalance()).isEqualByComparingTo("1100");
            assertThat(before.getDueInvoices()).extracting("id").containsExactly(s1.getId(), s2.getId());

            LedgerPaymentRequestDto pay = new LedgerPaymentRequestDto();
            pay.setAmount(new BigDecimal("800"));
            pay.setPaymentDate(LocalDate.parse("2026-02-01"));
            LedgerPaymentResultDto result = customerLedgerService.collect(karim.getUser_id(), pay);

            assertThat(result.getAmountApplied()).isEqualByComparingTo("800");
            assertThat(result.getRemainingDue()).isEqualByComparingTo("300");
            assertThat(result.getAllocations()).hasSize(2);
            assertThat(result.getAllocations().get(0).getInvoiceId()).isEqualTo(s1.getId());
            assertThat(result.getAllocations().get(0).getAmount()).isEqualByComparingTo("600");
            assertThat(result.getAllocations().get(1).getInvoiceId()).isEqualTo(s2.getId());
            assertThat(result.getAllocations().get(1).getAmount()).isEqualByComparingTo("200");

            Sale s1After = saleRepository.findById(s1.getId()).orElseThrow();
            assertThat(s1After.getPaymentStatus()).isEqualTo(PaymentStatus.PAID);
            Sale s2After = saleRepository.findById(s2.getId()).orElseThrow();
            assertThat(s2After.getPaymentStatus()).isEqualTo(PaymentStatus.PARTIAL);
            assertThat(s2After.getPaidAmount()).isEqualByComparingTo("200");

            LedgerStatementDto after = customerLedgerService.getStatement(karim.getUser_id(), null, null);
            assertThat(after.getClosingBalance()).isEqualByComparingTo("300");
            assertThat(after.getEntries()).filteredOn(e -> LedgerEntryDto.PAYMENT.equals(e.getType())).hasSize(2);
            // Running balance on the last line equals the closing balance.
            assertThat(after.getEntries().get(after.getEntries().size() - 1).getBalance()).isEqualByComparingTo("300");

            // A period statement carries earlier lines into the opening balance.
            LedgerStatementDto feb = customerLedgerService.getStatement(
                    karim.getUser_id(), LocalDate.parse("2026-02-01"), null);
            assertThat(feb.getOpeningBalance()).isEqualByComparingTo("1100");
            assertThat(feb.getClosingBalance()).isEqualByComparingTo("300");

            LedgerPaymentRequestDto tooMuch = new LedgerPaymentRequestDto();
            tooMuch.setAmount(new BigDecimal("301"));
            assertThatThrownBy(() -> customerLedgerService.collect(karim.getUser_id(), tooMuch))
                    .isInstanceOf(BusinessValidationException.class);
            return null;
        });
    }

    @Test
    void supplierDuesCanBePaidAndPaymentsDeleted() {
        Owner owner = registerBusiness();
        UserContext.setUserId(owner.userId());
        TenantContext.runAs(owner.tenantId(), () -> {
            User rahim = userRepository.saveAndFlush(party("Rahim Traders", UserType.SUPPLIER));
            Purchase p1 = purchaseRepository.saveAndFlush(purchase(rahim, "P-1", "2026-03-01", 1000, 0));
            Purchase p2 = purchaseRepository.saveAndFlush(purchase(rahim, "P-2", "2026-03-04", 500, 200));

            assertThat(supplierLedgerService.getSuppliers().get(0).getTotalDue()).isEqualByComparingTo("1300");

            LedgerPaymentRequestDto pay = new LedgerPaymentRequestDto();
            pay.setAmount(new BigDecimal("1100"));
            LedgerPaymentResultDto result = supplierLedgerService.pay(rahim.getUser_id(), pay);
            assertThat(result.getRemainingDue()).isEqualByComparingTo("200");
            assertThat(result.getAllocations()).extracting("invoiceId").containsExactly(p1.getId(), p2.getId());

            assertThat(purchaseRepository.findById(p1.getId()).orElseThrow().getPaymentStatus())
                    .isEqualTo(PaymentStatus.PAID);

            // Deleting the payment on P-2 puts its 100 back.
            Long p2PaymentId = supplierPaymentRepository.findByPurchaseIdAndDeletedFalse(p2.getId()).get(0).getId();
            supplierPaymentService.delete(p2PaymentId);
            Purchase p2After = purchaseRepository.findById(p2.getId()).orElseThrow();
            assertThat(p2After.getPaidAmount()).isEqualByComparingTo("200");
            assertThat(p2After.getPaymentStatus()).isEqualTo(PaymentStatus.PARTIAL);

            LedgerStatementDto st = supplierLedgerService.getStatement(rahim.getUser_id(), null, null);
            assertThat(st.getClosingBalance()).isEqualByComparingTo("300");
            assertThat(st.getParty().getTotalDue()).isEqualByComparingTo("300");
            return null;
        });
    }

    private static User party(String name, UserType type) {
        User u = new User();
        u.setFirstName(name);
        u.setPassword("not-used");
        u.setGender(Gender.MALE);
        u.setMobile("01700000000");
        u.setUserType(type);
        return u;
    }

    private static Sale sale(User customer, String ref, String date, int total, int paid) {
        Sale s = new Sale();
        s.setCustomer(customer);
        s.setReference(ref + "-" + UUID.randomUUID().toString().substring(0, 6));
        s.setSaleDate(LocalDate.parse(date));
        s.setTotalAmount(BigDecimal.valueOf(total));
        s.setPaidAmount(BigDecimal.valueOf(paid));
        s.setPaymentStatus(paid >= total ? PaymentStatus.PAID : paid == 0 ? PaymentStatus.UNPAID : PaymentStatus.PARTIAL);
        return s;
    }

    private static Purchase purchase(User supplier, String ref, String date, int total, int paid) {
        Purchase p = new Purchase();
        p.setSupplier(supplier);
        p.setReference(ref + "-" + UUID.randomUUID().toString().substring(0, 6));
        p.setPurchaseDate(LocalDate.parse(date));
        p.setTotalAmount(BigDecimal.valueOf(total));
        p.setPaidAmount(BigDecimal.valueOf(paid));
        p.setPaymentStatus(paid >= total ? PaymentStatus.PAID : paid == 0 ? PaymentStatus.UNPAID : PaymentStatus.PARTIAL);
        return p;
    }
}
