package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Dto.RoleDto;
import com.digitalrangersbd.DeepManage.Dto.UserDto;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Enum.Gender;
import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import com.digitalrangersbd.DeepManage.Service.RoleService;
import com.digitalrangersbd.DeepManage.Service.StockLedgerService;
import com.digitalrangersbd.DeepManage.Service.StockTransferService;
import com.digitalrangersbd.DeepManage.Service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.context.ActiveProfiles;

import java.util.EnumSet;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Calling the permission check is not the same as obeying it.
 *
 * <p>{@link RoleAuthorization#hasPermission} answers with a boolean, and seven
 * endpoints across the stock ledger and stock transfers called it and threw the
 * answer away:
 *
 * <pre>{@code roleAuthorization.hasPermission(userId, Permission.DELETE_STOCK);}</pre>
 *
 * <p>That line compiles, reads at a glance exactly like the checks around it,
 * and enforces nothing. Every signed-in person in the business could list the
 * stock ledger and create, edit and delete stock transfers no matter what their
 * role said — moving inventory between warehouses being one of the few things a
 * shop most wants held down.
 *
 * <p>Fixed by giving the check a form that cannot be ignored,
 * {@link RoleAuthorization#requirePermission}, which throws instead of
 * answering. These tests pin the behaviour rather than the shape of the call,
 * so they would fail again if a future edit went back to a discarded boolean.
 */
@SpringBootTest
@ActiveProfiles("test")
class StockAuthorizationTest {

    @Autowired RegistrationService registrationService;
    @Autowired UserService userService;
    @Autowired RoleService roleService;
    @Autowired StockLedgerService stockLedgerService;
    @Autowired StockTransferService stockTransferService;
    @Autowired JwtService jwtService;

    @AfterEach
    void clearContext() {
        TenantContext.clear();
        UserContext.clear();
    }

    // ── Fixtures ────────────────────────────────────────────────────────────

    private record Owner(String tenantId, String userId) {}

    private Owner registerBusiness() {
        RegisterDto dto = new RegisterDto();
        dto.setEmail("owner-" + UUID.randomUUID() + "@test.com");
        dto.setPassword("OwnerPass1");
        dto.setDisplayName("The Owner");
        dto.setBusinessName("Shop " + UUID.randomUUID());

        AuthResponseDto response = registrationService.register(dto);
        String token = response.accessToken();
        return new Owner(jwtService.extractTenantId(token), jwtService.extractUserId(token));
    }

    private <T> T asUser(Owner owner, String userId, Supplier<T> action) {
        UserContext.setUserId(userId);
        try {
            return TenantContext.runAs(owner.tenantId(), action);
        } finally {
            UserContext.clear();
        }
    }

    private String createRole(Owner owner, String name, Set<Permission> permissions) {
        RoleDto dto = new RoleDto();
        dto.setName(name);
        dto.setPermission(permissions);
        return asUser(owner, owner.userId(), () -> roleService.createRole(dto).getRole_id());
    }

    /** Someone whose role grants everything except the stock permissions. */
    private User createStaffWithoutStockAccess(Owner owner) {
        Set<Permission> everythingElse = EnumSet.complementOf(EnumSet.of(
                Permission.VIEW_STOCK, Permission.CREATE_STOCK,
                Permission.UPDATE_STOCK, Permission.DELETE_STOCK,
                Permission.VIEW_STOCK_REPORT));
        String roleId = createRole(owner, "Everything But Stock", everythingElse);

        UserDto dto = new UserDto();
        dto.setFirstName("Employee");
        dto.setLastName("One");
        dto.setEmail("staff-" + UUID.randomUUID() + "@test.com");
        dto.setPassword("StaffPass1");
        dto.setGender(Gender.MALE);
        dto.setRole_id(Set.of(roleId));
        return asUser(owner, owner.userId(), () -> userService.createUser(dto));
    }

    // ── Tests ───────────────────────────────────────────────────────────────

    /**
     * The ledger is the record of every stock movement in the business. Reading
     * it needs VIEW_STOCK_REPORT, and a role deliberately denied that must be
     * refused — this endpoint checked and then returned the page anyway.
     */
    @Test
    void theStockLedgerIsRefusedWithoutViewStockReport() {
        Owner owner = registerBusiness();
        User staff = createStaffWithoutStockAccess(owner);

        assertThatThrownBy(() -> asUser(owner, staff.getUser_id(),
                () -> stockLedgerService.getLedger(
                        null, null, null, null, null, null, null, PageRequest.of(0, 20))))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("VIEW_STOCK_REPORT");
    }

    /** The same endpoint still works for someone who is entitled to it. */
    @Test
    void theStockLedgerIsAllowedWithViewStockReport() {
        Owner owner = registerBusiness();

        assertThat(asUser(owner, owner.userId(),
                () -> stockLedgerService.getLedger(
                        null, null, null, null, null, null, null, PageRequest.of(0, 20))))
                .as("the owner holds every permission, so nothing should refuse them")
                .isNotNull();
    }

    /** Listing stock transfers needs VIEW_STOCK. */
    @Test
    void listingStockTransfersIsRefusedWithoutViewStock() {
        Owner owner = registerBusiness();
        User staff = createStaffWithoutStockAccess(owner);

        assertThatThrownBy(() -> asUser(owner, staff.getUser_id(),
                () -> stockTransferService.getAllStockTransfers()))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("VIEW_STOCK");
    }

    /**
     * Reading one transfer by id is a separate method with its own check, and a
     * separate place for the same mistake. The lookup that would throw "not
     * found" comes after the check, so a refusal here is the check firing.
     */
    @Test
    void readingASingleStockTransferIsRefusedWithoutViewStock() {
        Owner owner = registerBusiness();
        User staff = createStaffWithoutStockAccess(owner);

        assertThatThrownBy(() -> asUser(owner, staff.getUser_id(),
                () -> stockTransferService.getStockTransferById(1L)))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("VIEW_STOCK");
    }

    /**
     * Deleting a transfer needs DELETE_STOCK. Checked before the row is looked
     * up, so someone without the permission cannot even learn whether an id
     * exists.
     */
    @Test
    void deletingAStockTransferIsRefusedWithoutDeleteStock() {
        Owner owner = registerBusiness();
        User staff = createStaffWithoutStockAccess(owner);

        assertThatThrownBy(() -> asUser(owner, staff.getUser_id(), () -> {
            stockTransferService.deleteStockTransfer(1L);
            return null;
        }))
                .isInstanceOf(SecurityException.class)
                .hasMessageContaining("DELETE_STOCK");
    }
}
