package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Entity.Account;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.ShopSettings;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.Repository.AccountRepository;
import com.digitalrangersbd.DeepManage.Repository.OutletRepository;
import com.digitalrangersbd.DeepManage.Repository.PaymentTypeRepository;
import com.digitalrangersbd.DeepManage.Repository.RoleRepository;
import com.digitalrangersbd.DeepManage.Repository.ShopSettingsRepository;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import com.digitalrangersbd.DeepManage.Repository.WarehouseRepository;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.support.TransactionTemplate;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * Guards the ordering that signup depends on.
 *
 * <p>Hibernate reads the tenant identifier from the resolver once, when the
 * session opens — not per statement. So a {@code @Transactional} on
 * {@code RegistrationService.register} opens the session <em>before</em> the
 * method body establishes the new tenant, and every row a new business is made
 * of is written under the {@code UNSCOPED} sentinel instead of its own tenant.
 *
 * <p>That shipped, and the existing isolation suite stayed green throughout,
 * because those tests set the tenant themselves before opening a transaction —
 * the correct order — and so never exercised the service's own ordering. In a
 * real database the damage showed up twice: the first business's data was
 * invisible to the token it had just been issued, and the second business to
 * register collided with the first on {@code (tenant_id, name)}.
 *
 * <p>These tests call the service the way the controller does, and assert on
 * where the rows actually landed.
 */
@SpringBootTest
@ActiveProfiles("test")
class RegistrationTenantBindingTest {

    @Autowired RegistrationService registrationService;
    @Autowired JwtService jwtService;
    @Autowired RoleRepository roleRepository;
    @Autowired UserRepository userRepository;
    @Autowired WarehouseRepository warehouseRepository;
    @Autowired OutletRepository outletRepository;
    @Autowired PaymentTypeRepository paymentTypeRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired ShopSettingsRepository shopSettingsRepository;
    @Autowired TransactionTemplate tx;

    private RegisterDto dto(String email, String business) {
        RegisterDto dto = new RegisterDto();
        dto.setEmail(email);
        dto.setPassword("password123");
        dto.setDisplayName("Owner of " + business);
        dto.setBusinessName(business);
        return dto;
    }

    /** Everything signup creates must carry the new tenant, not the sentinel. */
    @Test
    void registrationWritesRowsUnderTheNewTenant() {
        String email = "reg-" + UUID.randomUUID() + "@test.com";
        AuthResponseDto response = registrationService.register(dto(email, "Ordering Test Co"));

        String tenantId = jwtService.extractTenantId(response.accessToken());
        assertThat(tenantId).isNotBlank();
        assertThat(tenantId).isNotEqualTo(TenantContext.UNSCOPED);

        // Read back through the tenant the caller was actually issued a token for.
        TenantContext.runAs(tenantId, () -> tx.executeWithoutResult(status -> {
            assertThat(roleRepository.findAll())
                    .as("owner role must be visible to its own tenant")
                    .extracting(Role::getName)
                    .contains("Owner");
            assertThat(userRepository.findAll())
                    .as("owner user must be visible to its own tenant")
                    .isNotEmpty();
            assertThat(warehouseRepository.findAll()).isNotEmpty();

            // Without an outlet and a payment type a new business cannot record a sale.
            assertThat(outletRepository.findAll()).isNotEmpty();
            assertThat(paymentTypeRepository.findAll()).isNotEmpty();
        }));
    }

    /**
     * The direct assertion on the bug: every row carries the real tenant id.
     *
     * <p>Checks the column each row was actually written with, rather than
     * counting rows under the sentinel — the latter needs native SQL (a
     * tenant-scoped query for the sentinel is the one thing {@code @TenantId}
     * rewrites out from under us) and the table name {@code user} is quoted
     * differently by every database.
     */
    @Test
    void registrationStampsTheRealTenantOnEveryRow() {
        AuthResponseDto response = registrationService.register(
                dto("stamp-" + UUID.randomUUID() + "@test.com", "Sentinel Check Co"));
        String tenantId = jwtService.extractTenantId(response.accessToken());

        TenantContext.runAs(tenantId, () -> tx.executeWithoutResult(status -> {
            assertThat(roleRepository.findAll()).isNotEmpty()
                    .allSatisfy(row -> assertThat(row.getTenantId()).isEqualTo(tenantId));
            assertThat(userRepository.findAll()).isNotEmpty()
                    .allSatisfy(row -> assertThat(row.getTenantId()).isEqualTo(tenantId));
            assertThat(warehouseRepository.findAll()).isNotEmpty()
                    .allSatisfy(row -> assertThat(row.getTenantId()).isEqualTo(tenantId));
            assertThat(outletRepository.findAll()).isNotEmpty()
                    .allSatisfy(row -> assertThat(row.getTenantId()).isEqualTo(tenantId));
            assertThat(paymentTypeRepository.findAll()).isNotEmpty()
                    .allSatisfy(row -> assertThat(row.getTenantId()).isEqualTo(tenantId));
        }));
    }

    /**
     * Two businesses, registered back to back, must not collide.
     *
     * <p>Both provision a role named "Owner" and a warehouse named "Main
     * Warehouse". Those names are unique per tenant, so this passes only while
     * the two tenants really are distinct.
     */
    @Test
    void twoBusinessesCanRegisterIndependently() {
        AuthResponseDto first = registrationService.register(
                dto("first-" + UUID.randomUUID() + "@test.com", "First Business"));
        AuthResponseDto second = registrationService.register(
                dto("second-" + UUID.randomUUID() + "@test.com", "Second Business"));

        String firstTenant = jwtService.extractTenantId(first.accessToken());
        String secondTenant = jwtService.extractTenantId(second.accessToken());
        assertThat(firstTenant).isNotEqualTo(secondTenant);

        // Each sees exactly its own owner role — not the other's, and not both.
        for (String tenantId : List.of(firstTenant, secondTenant)) {
            TenantContext.runAs(tenantId, () -> tx.executeWithoutResult(status ->
                    assertThat(roleRepository.findAll())
                            .as("each business owns exactly one role after signup")
                            .hasSize(1)));
        }
    }

    @Test
    void registrationPersistsPhoneNumberAcrossEntities() {
        String email = "phone-" + UUID.randomUUID() + "@test.com";
        String phone = "+8801712345678";
        RegisterDto dto = dto(email, "Phone Test Business");
        dto.setPhoneNumber(phone);

        AuthResponseDto response = registrationService.register(dto);
        String tenantId = jwtService.extractTenantId(response.accessToken());
        String accountId = jwtService.extractAccountId(response.accessToken());

        Account account = accountRepository.findById(accountId).orElseThrow();
        assertThat(account.getPhoneNumber()).isEqualTo(phone);

        TenantContext.runAs(tenantId, () -> tx.executeWithoutResult(status -> {
            User user = userRepository.findAll().stream().findFirst().orElseThrow();
            assertThat(user.getMobile()).isEqualTo(phone);

            ShopSettings settings = shopSettingsRepository.findAll().stream().findFirst().orElseThrow();
            assertThat(settings.getContactNumber()).isEqualTo(phone);
        }));
    }
}
