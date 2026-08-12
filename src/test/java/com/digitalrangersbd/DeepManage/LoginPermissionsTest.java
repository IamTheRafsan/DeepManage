package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.LoginDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Dto.RoleDto;
import com.digitalrangersbd.DeepManage.Dto.RoleUpdateDto;
import com.digitalrangersbd.DeepManage.Dto.UserDto;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Enum.Gender;
import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.RoleRepository;
import com.digitalrangersbd.DeepManage.Service.LoginService;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import com.digitalrangersbd.DeepManage.Service.RoleService;
import com.digitalrangersbd.DeepManage.Service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The client is told what it may do.
 *
 * <p>Until this existed the sign-in response carried role <em>names</em> and
 * nothing else, so the app had no way to know what a role could do — role names
 * are made up per business, and "Manager" in one shop is not "Manager" in
 * another. The result was that every screen was offered to everybody and the
 * limits were discovered as 403s after the fact: a cashier could open Add
 * Product, fill the form in, and only then be told no.
 *
 * <p>What is asserted here is that the list is <em>accurate</em> — the union of
 * the caller's roles, and nobody else's. It is a list for drawing menus, not a
 * gate; the gate is {@code RoleAuthorization} on the server, covered by
 * {@link RolePermissionSyncTest}. But an inaccurate list is worse than none: too
 * short and the user cannot reach work they are entitled to do, too long and
 * they are walked into a refusal.
 */
@SpringBootTest
@ActiveProfiles("test")
class LoginPermissionsTest {

    @Autowired RegistrationService registrationService;
    @Autowired LoginService loginService;
    @Autowired UserService userService;
    @Autowired RoleService roleService;
    @Autowired RoleRepository roleRepository;
    @Autowired JwtService jwtService;

    @AfterEach
    void clearContext() {
        TenantContext.clear();
        UserContext.clear();
    }

    // ── Fixtures ────────────────────────────────────────────────────────────

    private record Owner(String tenantId, String userId, String email) {}

    private Owner registerBusiness() {
        RegisterDto dto = new RegisterDto();
        dto.setEmail("owner-" + UUID.randomUUID() + "@test.com");
        dto.setPassword("OwnerPass1");
        dto.setDisplayName("The Owner");
        dto.setBusinessName("Shop " + UUID.randomUUID());

        AuthResponseDto response = registrationService.register(dto);
        String token = response.accessToken();
        return new Owner(jwtService.extractTenantId(token),
                jwtService.extractUserId(token), dto.getEmail());
    }

    private <T> T asOwner(Owner owner, Supplier<T> action) {
        UserContext.setUserId(owner.userId());
        try {
            return TenantContext.runAs(owner.tenantId(), action);
        } finally {
            UserContext.clear();
        }
    }

    private String ownerRoleId(Owner owner) {
        return asOwner(owner, () -> {
            List<Role> roles = roleRepository.findAll();
            return roles.get(0).getRole_id();
        });
    }

    private String createRole(Owner owner, String name, Set<Permission> permissions) {
        RoleDto dto = new RoleDto();
        dto.setName(name);
        dto.setPermission(permissions);
        return asOwner(owner, () -> roleService.createRole(dto).getRole_id());
    }

    private User createStaff(Owner owner, String email, Set<String> roleIds) {
        UserDto dto = new UserDto();
        dto.setFirstName("Employee");
        dto.setLastName("One");
        dto.setEmail(email);
        dto.setPassword("StaffPass1");
        dto.setGender(Gender.MALE);
        dto.setRole_id(roleIds);
        return asOwner(owner, () -> userService.createUser(dto));
    }

    private String newStaffEmail() {
        return "staff-" + UUID.randomUUID() + "@test.com";
    }

    /** The permissions the sign-in response hands the client. */
    private List<String> permissionsAfterLoginAs(String email, String password) {
        LoginDto dto = new LoginDto();
        dto.setEmail(email);
        dto.setPassword(password);
        return loginService.login(dto).user().getPermissions();
    }

    // ── Tests ───────────────────────────────────────────────────────────────

    /**
     * The owner is the case that has to work first: a business with one person
     * in it, who is allowed to do everything. An empty list here would hide the
     * whole app from the person who just created it.
     */
    @Test
    void theOwnerIsToldTheyCanDoEverything() {
        Owner owner = registerBusiness();

        assertThat(permissionsAfterLoginAs(owner.email(), "OwnerPass1"))
                .containsExactlyInAnyOrderElementsOf(
                        EnumSet.allOf(Permission.class).stream().map(Enum::name).toList());
    }

    /**
     * A cashier is told they can view sales, and is <em>not</em> told they can
     * delete them. The second half is the point: an over-long list walks the
     * user into a refusal the server was always going to give.
     */
    @Test
    void aStaffMemberIsToldOnlyWhatTheirRoleAllows() {
        Owner owner = registerBusiness();
        String cashierId = createRole(owner, "Cashier",
                EnumSet.of(Permission.VIEW_SALE, Permission.CREATE_SALE));
        String email = newStaffEmail();
        createStaff(owner, email, Set.of(cashierId));

        assertThat(permissionsAfterLoginAs(email, "StaffPass1"))
                .containsExactlyInAnyOrder("VIEW_SALE", "CREATE_SALE");
    }

    /**
     * Two roles are a union, not a choice. Holding a permission through any one
     * of them is enough — which is how the server decides — and the overlap
     * between them is reported once, since the client reads this as a set.
     */
    @Test
    void permissionsFromSeveralRolesAreMergedAndNotRepeated() {
        Owner owner = registerBusiness();
        String cashierId = createRole(owner, "Cashier",
                EnumSet.of(Permission.VIEW_SALE, Permission.VIEW_PRODUCT));
        String stockistId = createRole(owner, "Stockist",
                EnumSet.of(Permission.VIEW_PRODUCT, Permission.VIEW_STOCK));
        String email = newStaffEmail();
        createStaff(owner, email, Set.of(cashierId, stockistId));

        assertThat(permissionsAfterLoginAs(email, "StaffPass1"))
                .containsExactlyInAnyOrder("VIEW_SALE", "VIEW_PRODUCT", "VIEW_STOCK");
    }

    /**
     * Someone with a role that grants nothing gets an empty list rather than a
     * null. The app treats "no permissions" as "no menu items"; a null would be
     * a crash on the first check instead.
     */
    @Test
    void aRoleThatGrantsNothingReportsAnEmptyListRatherThanNull() {
        Owner owner = registerBusiness();
        String benchedId = createRole(owner, "Benched", EnumSet.noneOf(Permission.class));
        String email = newStaffEmail();
        createStaff(owner, email, Set.of(benchedId));

        assertThat(permissionsAfterLoginAs(email, "StaffPass1")).isNotNull().isEmpty();
    }

    /**
     * Editing a role has to reach the next sign-in. The list is a snapshot taken
     * when the token is issued, so a promotion the user cannot see until they
     * sign in again is expected — one they never see is the bug.
     */
    @Test
    void editingARoleChangesWhatItsHoldersAreToldOnTheirNextSignIn() {
        Owner owner = registerBusiness();
        String cashierId = createRole(owner, "Cashier", EnumSet.of(Permission.VIEW_SALE));
        String email = newStaffEmail();
        createStaff(owner, email, Set.of(cashierId));

        assertThat(permissionsAfterLoginAs(email, "StaffPass1"))
                .doesNotContain("VIEW_PROFIT_LOSS_REPORT");

        RoleUpdateDto update = new RoleUpdateDto();
        update.setPermission(EnumSet.of(Permission.VIEW_SALE, Permission.VIEW_PROFIT_LOSS_REPORT));
        asOwner(owner, () -> roleService.updateRole(cashierId, update));

        assertThat(permissionsAfterLoginAs(email, "StaffPass1"))
                .containsExactlyInAnyOrder("VIEW_SALE", "VIEW_PROFIT_LOSS_REPORT");
    }

    /**
     * Refreshing rebuilds the profile, so the app picks up a change in access
     * within an hour without anyone signing out and in again. This is the only
     * thing that keeps a revoked permission from staying on someone's menu for
     * as long as they keep the app open.
     */
    @Test
    void refreshingReportsThePermissionsAsTheyAreNow() {
        Owner owner = registerBusiness();
        String cashierId = createRole(owner, "Cashier",
                EnumSet.of(Permission.VIEW_SALE, Permission.DELETE_SALE));
        String email = newStaffEmail();
        createStaff(owner, email, Set.of(cashierId));

        LoginDto login = new LoginDto();
        login.setEmail(email);
        login.setPassword("StaffPass1");
        String refreshToken = loginService.login(login).refreshToken();

        RoleUpdateDto update = new RoleUpdateDto();
        update.setPermission(EnumSet.of(Permission.VIEW_SALE));
        asOwner(owner, () -> roleService.updateRole(cashierId, update));

        assertThat(loginService.refresh(refreshToken).user().getPermissions())
                .as("the permission taken away is gone from the refreshed profile")
                .containsExactly("VIEW_SALE");
    }

    /**
     * One business's permissions do not leak into another's response. Roles are
     * tenant-scoped rows, and this list is built by reading them — so a profile
     * assembled outside the tenant's scope would come back empty, and one
     * assembled in the wrong scope would come back wrong.
     */
    @Test
    void twoBusinessesAreToldTheirOwnPermissions() {
        Owner first = registerBusiness();
        Owner second = registerBusiness();

        String cashierId = createRole(first, "Cashier", EnumSet.of(Permission.VIEW_SALE));
        String stockistId = createRole(second, "Stockist", EnumSet.of(Permission.VIEW_STOCK));

        String firstStaff = newStaffEmail();
        String secondStaff = newStaffEmail();
        createStaff(first, firstStaff, Set.of(cashierId));
        createStaff(second, secondStaff, Set.of(stockistId));

        assertThat(permissionsAfterLoginAs(firstStaff, "StaffPass1"))
                .containsExactly("VIEW_SALE");
        assertThat(permissionsAfterLoginAs(secondStaff, "StaffPass1"))
                .containsExactly("VIEW_STOCK");
    }

    /**
     * The owner's own role is a role like any other, so narrowing it narrows
     * what the owner is offered. Worth pinning: the sign-in path could plausibly
     * have special-cased the owner into "everything", and that would silently
     * survive an owner deliberately limiting themselves.
     */
    @Test
    void narrowingTheOwnerRoleNarrowsWhatTheOwnerIsTold() {
        Owner owner = registerBusiness();
        String roleId = ownerRoleId(owner);

        RoleUpdateDto update = new RoleUpdateDto();
        update.setPermission(EnumSet.of(Permission.VIEW_DASHBOARD, Permission.VIEW_SALE));
        asOwner(owner, () -> roleService.updateRole(roleId, update));

        assertThat(permissionsAfterLoginAs(owner.email(), "OwnerPass1"))
                .containsExactlyInAnyOrder("VIEW_DASHBOARD", "VIEW_SALE");
    }
}
