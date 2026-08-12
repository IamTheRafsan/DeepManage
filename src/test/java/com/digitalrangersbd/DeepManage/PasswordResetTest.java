package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.LoginDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Dto.ResetPasswordDto;
import com.digitalrangersbd.DeepManage.Dto.RoleDto;
import com.digitalrangersbd.DeepManage.Dto.UserDto;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Enum.Gender;
import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.digitalrangersbd.DeepManage.Exception.AuthenticationFailedException;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.AccountRepository;
import com.digitalrangersbd.DeepManage.Repository.RoleRepository;
import com.digitalrangersbd.DeepManage.Service.LoginService;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import com.digitalrangersbd.DeepManage.Service.RoleService;
import com.digitalrangersbd.DeepManage.Service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * An owner must be able to let a staff member who has forgotten their password
 * back in.
 *
 * <p>There is no self-service reset — that needs an email channel this
 * deployment has not got — so this endpoint is the only route back for a
 * forgotten password, and until it existed the answer was a hand-written UPDATE
 * against the database.
 *
 * <p>Asserted across the seam, like {@link StaffProvisioningTest}: the reset
 * goes through {@link UserService} and the proof is that
 * {@link LoginService} accepts the new password and refuses the old one.
 * Checking the hash on {@code account} would pass just as well if login read a
 * different column, which is precisely the mistake this area of the code has
 * made before.
 */
@SpringBootTest
@ActiveProfiles("test")
class PasswordResetTest {

    @Autowired RegistrationService registrationService;
    @Autowired LoginService loginService;
    @Autowired UserService userService;
    @Autowired RoleService roleService;
    @Autowired JwtService jwtService;
    @Autowired RoleRepository roleRepository;
    @Autowired AccountRepository accountRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @AfterEach
    void clearContext() {
        TenantContext.clear();
        UserContext.clear();
    }

    // ── Fixtures ────────────────────────────────────────────────────────────

    private record Owner(String tenantId, String userId, String email) {}

    private Owner registerBusiness() {
        String email = "owner-" + UUID.randomUUID() + "@test.com";
        RegisterDto dto = new RegisterDto();
        dto.setEmail(email);
        dto.setPassword("OwnerPass1");
        dto.setDisplayName("The Owner");
        dto.setBusinessName("Shop " + UUID.randomUUID());

        AuthResponseDto response = registrationService.register(dto);
        String token = response.accessToken();
        return new Owner(jwtService.extractTenantId(token), jwtService.extractUserId(token), email);
    }

    private <T> T asOwner(Owner owner, Supplier<T> action) {
        return asUser(owner, owner.userId(), action);
    }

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

    /** A staff member with a known password and a role the caller chooses. */
    private User createStaff(Owner owner, String email, String roleId) {
        UserDto dto = new UserDto();
        dto.setFirstName("Employee");
        dto.setLastName("One");
        dto.setEmail(email);
        dto.setPassword("StaffPass1");
        dto.setGender(Gender.MALE);
        dto.setRole_id(Set.of(roleId));
        return asOwner(owner, () -> userService.createUser(dto));
    }

    private String newStaffEmail() {
        return "staff-" + UUID.randomUUID() + "@test.com";
    }

    private ResetPasswordDto reset(String password) {
        ResetPasswordDto dto = new ResetPasswordDto();
        dto.setNewPassword(password);
        return dto;
    }

    // ── Tests ───────────────────────────────────────────────────────────────

    /** The whole point: the new password is the one that now signs them in. */
    @Test
    void resettingAStaffPasswordChangesTheOneUsedToSignIn() {
        Owner owner = registerBusiness();
        String email = newStaffEmail();
        User staff = createStaff(owner, email, ownerRoleId(owner));

        asOwner(owner, () -> {
            userService.resetPassword(staff.getUser_id(), reset("FreshPass1"));
            return null;
        });

        LoginDto withNew = new LoginDto();
        withNew.setEmail(email);
        withNew.setPassword("FreshPass1");
        assertThat(loginService.login(withNew).accessToken()).isNotNull();
    }

    /** The direction that matters: whoever knew the old one no longer gets in. */
    @Test
    void theOldPasswordStopsWorkingAfterAReset() {
        Owner owner = registerBusiness();
        String email = newStaffEmail();
        User staff = createStaff(owner, email, ownerRoleId(owner));

        asOwner(owner, () -> {
            userService.resetPassword(staff.getUser_id(), reset("FreshPass1"));
            return null;
        });

        LoginDto withOld = new LoginDto();
        withOld.setEmail(email);
        withOld.setPassword("StaffPass1");
        assertThatThrownBy(() -> loginService.login(withOld))
                .isInstanceOf(AuthenticationFailedException.class);
    }

    /** Never the plaintext, on either column. */
    @Test
    void theResetPasswordIsStoredHashed() {
        Owner owner = registerBusiness();
        String email = newStaffEmail();
        User staff = createStaff(owner, email, ownerRoleId(owner));

        asOwner(owner, () -> {
            userService.resetPassword(staff.getUser_id(), reset("FreshPass1"));
            return null;
        });

        assertThat(accountRepository.findByEmailIgnoreCase(email).orElseThrow().getPasswordHash())
                .isNotEqualTo("FreshPass1");
        assertThat(passwordEncoder.matches("FreshPass1",
                accountRepository.findByEmailIgnoreCase(email).orElseThrow().getPasswordHash()))
                .isTrue();
    }

    /**
     * Resetting is administering a user, so it takes {@code UPDATE_USER}.
     * Without this check any cashier could set the owner's password and take the
     * business — the endpoint asks for no current password, by design.
     */
    @Test
    void aStaffMemberWithoutUpdateUserCannotResetAnyonesPassword() {
        Owner owner = registerBusiness();
        String cashierRole = createRole(owner, "Cashier", EnumSet.of(Permission.VIEW_SALE));
        User cashier = createStaff(owner, newStaffEmail(), cashierRole);
        User colleague = createStaff(owner, newStaffEmail(), cashierRole);

        assertThatThrownBy(() -> asUser(owner, cashier.getUser_id(),
                () -> {
                    userService.resetPassword(colleague.getUser_id(), reset("FreshPass1"));
                    return null;
                }))
                .isInstanceOf(SecurityException.class);
    }

    /**
     * A deleted person's membership is REVOKED, so no password will let them in.
     * Reporting success would send the owner off to debug a login that was never
     * going to work.
     */
    @Test
    void resettingThePasswordOfADeletedUserIsRefused() {
        Owner owner = registerBusiness();
        String email = newStaffEmail();
        User staff = createStaff(owner, email, ownerRoleId(owner));

        asOwner(owner, () -> userService.deleteUser(staff.getUser_id()));

        assertThatThrownBy(() -> asOwner(owner, () -> {
            userService.resetPassword(staff.getUser_id(), reset("FreshPass1"));
            return null;
        }))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("deleted");
    }

    /**
     * Businesses are separate. The permission check passes — this owner does
     * administer users — so only the tenant scoping stands between them and
     * another shop's account, and it has to hold.
     */
    @Test
    void anOwnerCannotResetAPasswordInAnotherBusiness() {
        Owner first = registerBusiness();
        Owner second = registerBusiness();
        User theirStaff = createStaff(second, newStaffEmail(), ownerRoleId(second));

        assertThatThrownBy(() -> asOwner(first, () -> {
            userService.resetPassword(theirStaff.getUser_id(), reset("FreshPass1"));
            return null;
        }))
                .isInstanceOf(RuntimeException.class);
    }
}
