package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Dto.RoleDto;
import com.digitalrangersbd.DeepManage.Dto.RoleUpdateDto;
import com.digitalrangersbd.DeepManage.Dto.UserDto;
import com.digitalrangersbd.DeepManage.Dto.UserUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Enum.Gender;
import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.RoleRepository;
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
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * Changing what someone is allowed to do must change what they can actually do.
 *
 * <p>Permissions are resolved from {@code Membership.roles} — both
 * {@code JwtAuthFilter} and {@link RoleAuthorization} read them from there, and
 * nothing reads {@code User.role}. So the two writing paths that a manager would
 * expect to change access, editing a role's permissions and reassigning a
 * person's role, are only effective if they reach the membership. A change that
 * stops at {@code User.role} looks like it worked in the UI and grants nothing.
 */
@SpringBootTest
@ActiveProfiles("test")
class RolePermissionSyncTest {

    @Autowired RegistrationService registrationService;
    @Autowired UserService userService;
    @Autowired RoleService roleService;
    @Autowired RoleAuthorization roleAuthorization;
    @Autowired RoleRepository roleRepository;
    @Autowired JwtService jwtService;

    @AfterEach
    void clearContext() {
        TenantContext.clear();
        UserContext.clear();
    }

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

    /** Runs as the given tenant-local user, the way an authenticated request does. */
    private <T> T asUser(Owner owner, String userId, Supplier<T> action) {
        UserContext.setUserId(userId);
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

    private User createStaff(Owner owner, String roleId) {
        UserDto dto = new UserDto();
        dto.setFirstName("Employee");
        dto.setLastName("One");
        dto.setEmail("staff-" + UUID.randomUUID() + "@test.com");
        dto.setPassword("StaffPass1");
        dto.setGender(Gender.MALE);
        dto.setRole_id(Set.of(roleId));
        return asOwner(owner, () -> userService.createUser(dto));
    }

    // ── Tests ───────────────────────────────────────────────────────────────

    /**
     * Granting a permission to a role must grant it to the people holding that
     * role. Otherwise "give the cashiers access to sales" is a no-op.
     */
    @Test
    void grantingAPermissionToARoleGrantsItToItsHolders() {
        Owner owner = registerBusiness();
        String cashierId = createRole(owner, "Cashier", EnumSet.of(Permission.VIEW_SALE));
        User staff = createStaff(owner, cashierId);

        assertThat(asUser(owner, staff.getUser_id(),
                () -> roleAuthorization.hasPermission(staff.getUser_id(), Permission.CREATE_SALE)))
                .as("precondition: the cashier cannot create sales yet")
                .isFalse();

        RoleUpdateDto update = new RoleUpdateDto();
        update.setPermission(EnumSet.of(Permission.VIEW_SALE, Permission.CREATE_SALE));
        asOwner(owner, () -> roleService.updateRole(cashierId, update));

        assertThat(asUser(owner, staff.getUser_id(),
                () -> roleAuthorization.hasPermission(staff.getUser_id(), Permission.CREATE_SALE)))
                .as("after granting CREATE_SALE to the Cashier role")
                .isTrue();
    }

    /**
     * Revoking a permission from a role must revoke it from its holders — the
     * direction that actually matters for security.
     */
    @Test
    void revokingAPermissionFromARoleRevokesItFromItsHolders() {
        Owner owner = registerBusiness();
        String cashierId = createRole(owner, "Cashier",
                EnumSet.of(Permission.VIEW_SALE, Permission.DELETE_SALE));
        User staff = createStaff(owner, cashierId);

        assertThat(asUser(owner, staff.getUser_id(),
                () -> roleAuthorization.hasPermission(staff.getUser_id(), Permission.DELETE_SALE)))
                .isTrue();

        RoleUpdateDto update = new RoleUpdateDto();
        update.setPermission(EnumSet.of(Permission.VIEW_SALE));
        asOwner(owner, () -> roleService.updateRole(cashierId, update));

        assertThat(asUser(owner, staff.getUser_id(),
                () -> roleAuthorization.hasPermission(staff.getUser_id(), Permission.DELETE_SALE)))
                .as("after removing DELETE_SALE from the Cashier role")
                .isFalse();
    }

    /**
     * Reassigning someone from one role to another must move their permissions
     * with them. {@code /user/update} writes {@code User.role}; nothing
     * authorises off that column.
     */
    @Test
    void reassigningAUsersRoleChangesTheirPermissions() {
        Owner owner = registerBusiness();
        String cashierId = createRole(owner, "Cashier", EnumSet.of(Permission.VIEW_SALE));
        String managerId = createRole(owner, "Manager",
                EnumSet.of(Permission.VIEW_SALE, Permission.VIEW_PROFIT_LOSS_REPORT));
        User staff = createStaff(owner, cashierId);

        assertThat(asUser(owner, staff.getUser_id(), () -> roleAuthorization
                .hasPermission(staff.getUser_id(), Permission.VIEW_PROFIT_LOSS_REPORT)))
                .isFalse();

        UserUpdateDto update = new UserUpdateDto();
        update.setRole_id(Set.of(managerId));
        asOwner(owner, () -> userService.updateUser(staff.getUser_id(), update));

        assertThat(asUser(owner, staff.getUser_id(), () -> roleAuthorization
                .hasPermission(staff.getUser_id(), Permission.VIEW_PROFIT_LOSS_REPORT)))
                .as("after promoting the cashier to Manager")
                .isTrue();
    }

    /**
     * Demotion is the same operation in the direction that matters: the
     * permissions of the role they left must not follow them.
     */
    @Test
    void reassigningAUsersRoleRemovesThePermissionsOfTheOldRole() {
        Owner owner = registerBusiness();
        String managerId = createRole(owner, "Manager",
                EnumSet.of(Permission.VIEW_SALE, Permission.DELETE_SALE));
        String cashierId = createRole(owner, "Cashier", EnumSet.of(Permission.VIEW_SALE));
        User staff = createStaff(owner, managerId);

        assertThat(asUser(owner, staff.getUser_id(),
                () -> roleAuthorization.hasPermission(staff.getUser_id(), Permission.DELETE_SALE)))
                .isTrue();

        UserUpdateDto update = new UserUpdateDto();
        update.setRole_id(Set.of(cashierId));
        asOwner(owner, () -> userService.updateUser(staff.getUser_id(), update));

        assertThat(asUser(owner, staff.getUser_id(),
                () -> roleAuthorization.hasPermission(staff.getUser_id(), Permission.DELETE_SALE)))
                .as("after demoting the manager to Cashier")
                .isFalse();
    }

    /**
     * Deleting is a soft delete and leaves the membership links intact, so a
     * role deleted while someone holds it would keep granting its permissions
     * while no longer appearing in the role list — invisible standing access.
     * Refused instead, naming who still holds it.
     */
    @Test
    void aRoleStillAssignedToSomeoneCannotBeDeleted() {
        Owner owner = registerBusiness();
        String tempId = createRole(owner, "Temp", EnumSet.of(Permission.DELETE_SALE));
        User staff = createStaff(owner, tempId);

        assertThatThrownBy(() -> asOwner(owner, () -> roleService.deleteRole(tempId)))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("still assigned")
                .hasMessageContaining("Employee");

        // Still fully in force, rather than half-deleted.
        assertThat(asUser(owner, staff.getUser_id(),
                () -> roleAuthorization.hasPermission(staff.getUser_id(), Permission.DELETE_SALE)))
                .isTrue();
    }

    /** The owner cannot strip their own business of its only administrator. */
    @Test
    void theOwnerRoleCannotBeDeletedWhileTheOwnerHoldsIt() {
        Owner owner = registerBusiness();
        // Resolved outside the assertion: asOwner clears UserContext on the way
        // out, so nesting one inside another leaves deleteRole with no caller
        // and it would fail on the permission check instead of the rule here.
        String roleId = ownerRoleId(owner);

        assertThatThrownBy(() -> asOwner(owner, () -> roleService.deleteRole(roleId)))
                .isInstanceOf(BusinessValidationException.class);
    }

    /** Once nobody holds it, the role goes — and takes its permissions with it. */
    @Test
    void aRoleCanBeDeletedOnceItsHoldersHaveBeenReassigned() {
        Owner owner = registerBusiness();
        String tempId = createRole(owner, "Temp", EnumSet.of(Permission.DELETE_SALE));
        String cashierId = createRole(owner, "Cashier", EnumSet.of(Permission.VIEW_SALE));
        User staff = createStaff(owner, tempId);

        UserUpdateDto update = new UserUpdateDto();
        update.setRole_id(Set.of(cashierId));
        asOwner(owner, () -> userService.updateUser(staff.getUser_id(), update));

        asOwner(owner, () -> roleService.deleteRole(tempId));

        assertThat(asUser(owner, staff.getUser_id(),
                () -> roleAuthorization.hasPermission(staff.getUser_id(), Permission.DELETE_SALE)))
                .as("the reassigned user no longer draws anything from the deleted role")
                .isFalse();
    }

    /**
     * A revoked membership cannot authenticate, so the role it still references
     * grants nothing and must not pin that role forever. Without this, every
     * staff member ever removed would block deletion of the role they held.
     */
    @Test
    void aRoleHeldOnlyByARemovedStaffMemberCanStillBeDeleted() {
        Owner owner = registerBusiness();
        String tempId = createRole(owner, "Temp", EnumSet.of(Permission.DELETE_SALE));
        User staff = createStaff(owner, tempId);

        asOwner(owner, () -> userService.deleteUser(staff.getUser_id()));

        asOwner(owner, () -> roleService.deleteRole(tempId));

        assertThat(asOwner(owner, () -> roleRepository.findById(tempId)))
                .get()
                .extracting(Role::isDeleted)
                .isEqualTo(true);
    }
}
