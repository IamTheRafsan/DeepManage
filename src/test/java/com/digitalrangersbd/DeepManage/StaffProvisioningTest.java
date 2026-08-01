package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.ChangePasswordDto;
import com.digitalrangersbd.DeepManage.Dto.LoginDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Dto.UserDto;
import com.digitalrangersbd.DeepManage.Dto.UserUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Account;
import com.digitalrangersbd.DeepManage.Entity.Membership;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Enum.Gender;
import com.digitalrangersbd.DeepManage.Enum.MembershipStatus;
import com.digitalrangersbd.DeepManage.Exception.AuthenticationFailedException;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.AccountRepository;
import com.digitalrangersbd.DeepManage.Repository.MembershipRepository;
import com.digitalrangersbd.DeepManage.Repository.RoleRepository;
import com.digitalrangersbd.DeepManage.Service.LoginService;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import com.digitalrangersbd.DeepManage.Service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A staff member created by an owner must be able to sign in.
 *
 * <p>This did not hold for a long time and nothing caught it. {@code /user/add}
 * wrote a tenant-local {@code User} row and stopped there, but sign-in
 * authenticates against {@code account} and authorises against {@code membership}
 * — neither of which existed. The endpoint answered 201, the person appeared in
 * the business's user list, and {@code /auth/login} then told them "Email or
 * password is incorrect", which is exactly the wrong diagnosis: their password
 * was fine, they had no login identity at all.
 *
 * <p>The tests below therefore assert across the seam rather than either side of
 * it: create through {@link UserService}, authenticate through
 * {@link LoginService}. A change that keeps the two consistent within themselves
 * but out of step with each other is the failure mode being guarded, and only a
 * test that crosses over can see it.
 */
@SpringBootTest
@ActiveProfiles("test")
class StaffProvisioningTest {

    @Autowired RegistrationService registrationService;
    @Autowired LoginService loginService;
    @Autowired UserService userService;
    @Autowired JwtService jwtService;
    @Autowired AccountRepository accountRepository;
    @Autowired MembershipRepository membershipRepository;
    @Autowired RoleRepository roleRepository;
    @Autowired PasswordEncoder passwordEncoder;

    @AfterEach
    void clearContext() {
        TenantContext.clear();
        UserContext.clear();
    }

    // ── Fixtures ────────────────────────────────────────────────────────────

    /** A business with its owner signed in, exactly as a real request arrives. */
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

    /**
     * Binds the request-scoped state the auth filter would have bound.
     *
     * <p>The tenant has to be established before {@code UserService}'s
     * transaction opens: Hibernate resolves the tenant identifier once per
     * session, so binding it afterwards writes rows under the wrong discriminator.
     */
    private <T> T asOwner(Owner owner, java.util.function.Supplier<T> action) {
        UserContext.setUserId(owner.userId());
        try {
            return TenantContext.runAs(owner.tenantId(), action);
        } finally {
            UserContext.clear();
        }
    }

    private UserDto staffDto(String email, String roleId) {
        UserDto dto = new UserDto();
        dto.setFirstName("Employee");
        dto.setLastName("One");
        dto.setEmail(email);
        dto.setPassword("StaffPass1");
        dto.setGender(Gender.MALE);
        dto.setRole_id(Set.of(roleId));
        return dto;
    }

    private String ownerRoleId(Owner owner) {
        return asOwner(owner, () -> {
            List<Role> roles = roleRepository.findAll();
            assertThat(roles).isNotEmpty();
            return roles.get(0).getRole_id();
        });
    }

    private String newStaffEmail() {
        return "staff-" + UUID.randomUUID() + "@test.com";
    }

    // ── Tests ───────────────────────────────────────────────────────────────

    /** The whole point: created by the owner, and able to sign in afterwards. */
    @Test
    void aStaffMemberCreatedByTheOwnerCanSignIn() {
        Owner owner = registerBusiness();
        String email = newStaffEmail();

        String roleId = ownerRoleId(owner);
        User staff = asOwner(owner, () -> userService.createUser(staffDto(email, roleId)));

        LoginDto login = new LoginDto();
        login.setEmail(email);
        login.setPassword("StaffPass1");
        AuthResponseDto response = loginService.login(login);

        assertThat(response.accessToken()).isNotNull();
        // Signed into the owner's business, as that owner's employee — not into
        // a business of their own, and not into no business at all.
        assertThat(jwtService.extractTenantId(response.accessToken())).isEqualTo(owner.tenantId());
        assertThat(jwtService.extractUserId(response.accessToken())).isEqualTo(staff.getUser_id());
    }

    /** The tenant comes from the owner's session, never from the email address. */
    @Test
    void theStaffMemberLandsInTheOwnersBusinessNotSomewhereElse() {
        Owner first = registerBusiness();
        Owner second = registerBusiness();
        String email = newStaffEmail();

        String roleId = ownerRoleId(second);
        User staff = asOwner(second, () -> userService.createUser(staffDto(email, roleId)));

        Optional<Membership> membership = membershipRepository
                .findForUserAndTenant(staff.getUser_id(), second.tenantId());
        assertThat(membership).isPresent();
        assertThat(membership.get().getStatus()).isEqualTo(MembershipStatus.ACTIVE);
        assertThat(membershipRepository.findForUserAndTenant(staff.getUser_id(), first.tenantId()))
                .isEmpty();
    }

    /**
     * Accounts are platform-wide, so an email already in use elsewhere has to be
     * refused here — not left to fail on the unique index as an opaque 500.
     */
    @Test
    void anEmailAlreadyUsedByAnotherBusinessIsRejected() {
        Owner first = registerBusiness();
        Owner second = registerBusiness();

        String roleId = ownerRoleId(second);
        assertThatThrownBy(() ->
                asOwner(second, () -> userService.createUser(staffDto(first.email(), roleId))))
                .isInstanceOf(BusinessValidationException.class)
                .hasMessageContaining("already exists");
    }

    /**
     * Deleting has to withdraw sign-in too. {@code User.deleted} is read only by
     * this application's own queries; authentication goes through membership, so
     * a deleted person whose membership survived could still log in and work.
     */
    @Test
    void deletingAStaffMemberStopsThemSigningIn() {
        Owner owner = registerBusiness();
        String email = newStaffEmail();
        String roleId = ownerRoleId(owner);
        User staff = asOwner(owner, () -> userService.createUser(staffDto(email, roleId)));

        asOwner(owner, () -> userService.deleteUser(staff.getUser_id()));

        LoginDto login = new LoginDto();
        login.setEmail(email);
        login.setPassword("StaffPass1");
        assertThatThrownBy(() -> loginService.login(login))
                .isInstanceOf(AuthenticationFailedException.class);

        assertThat(membershipRepository.findForUserAndTenant(staff.getUser_id(), owner.tenantId()))
                .isPresent()
                .get()
                // Revoked, not deleted: audit rows still name this person.
                .extracting(Membership::getStatus)
                .isEqualTo(MembershipStatus.REVOKED);
    }

    /** Locking yourself out of your own shop, with possibly no one able to undo it. */
    @Test
    void anOwnerCannotDeleteThemselves() {
        Owner owner = registerBusiness();

        assertThatThrownBy(() -> asOwner(owner, () -> userService.deleteUser(owner.userId())))
                .isInstanceOf(BusinessValidationException.class);
    }

    /** Sign-in reads account.email, so a rename that stops there is invisible to it. */
    @Test
    void renamingTheEmailMovesTheLoginWithIt() {
        Owner owner = registerBusiness();
        String email = newStaffEmail();
        String renamed = newStaffEmail();
        String roleId = ownerRoleId(owner);
        User staff = asOwner(owner, () -> userService.createUser(staffDto(email, roleId)));

        UserUpdateDto update = new UserUpdateDto();
        update.setEmail(renamed);
        asOwner(owner, () -> userService.updateUser(staff.getUser_id(), update));

        LoginDto withNew = new LoginDto();
        withNew.setEmail(renamed);
        withNew.setPassword("StaffPass1");
        assertThat(loginService.login(withNew).accessToken()).isNotNull();

        LoginDto withOld = new LoginDto();
        withOld.setEmail(email);
        withOld.setPassword("StaffPass1");
        assertThatThrownBy(() -> loginService.login(withOld))
                .isInstanceOf(AuthenticationFailedException.class);
    }

    /**
     * The password check and the password write both have to be against the
     * account. Verifying against {@code User.password} accepted a value the user
     * had never typed and wrote the new one where login does not look, so the
     * change reported success and the old password kept working.
     */
    @Test
    void changingThePasswordChangesTheOneUsedToSignIn() {
        Owner owner = registerBusiness();
        String email = newStaffEmail();
        String roleId = ownerRoleId(owner);
        User staff = asOwner(owner, () -> userService.createUser(staffDto(email, roleId)));

        ChangePasswordDto change = new ChangePasswordDto();
        change.setCurrentPassword("StaffPass1");
        change.setNewPassword("StaffPass2");
        change.setConfirmPassword("StaffPass2");
        asOwner(owner, () -> {
            UserContext.setUserId(staff.getUser_id());
            userService.changePassword(staff.getUser_id(), change);
            return null;
        });

        LoginDto withNew = new LoginDto();
        withNew.setEmail(email);
        withNew.setPassword("StaffPass2");
        assertThat(loginService.login(withNew).accessToken()).isNotNull();

        LoginDto withOld = new LoginDto();
        withOld.setEmail(email);
        withOld.setPassword("StaffPass1");
        assertThatThrownBy(() -> loginService.login(withOld))
                .isInstanceOf(AuthenticationFailedException.class);
    }

    /**
     * An owner's {@code User.password} is an empty string — registration never
     * sets it — so checking the current password against that column failed for
     * every owner on the platform, with the misleading "Current password is
     * incorrect".
     */
    @Test
    void anOwnerCanChangeTheirOwnPassword() {
        Owner owner = registerBusiness();

        ChangePasswordDto change = new ChangePasswordDto();
        change.setCurrentPassword("OwnerPass1");
        change.setNewPassword("OwnerPass2");
        change.setConfirmPassword("OwnerPass2");
        asOwner(owner, () -> {
            userService.changePassword(owner.userId(), change);
            return null;
        });

        LoginDto login = new LoginDto();
        login.setEmail(owner.email());
        login.setPassword("OwnerPass2");
        assertThat(loginService.login(login).accessToken()).isNotNull();
    }

    /** The account carries the hash; the legacy user column must not be the plaintext. */
    @Test
    void theStaffPasswordIsStoredHashedOnTheAccount() {
        Owner owner = registerBusiness();
        String email = newStaffEmail();
        String roleId = ownerRoleId(owner);
        asOwner(owner, () -> userService.createUser(staffDto(email, roleId)));

        Account account = accountRepository.findByEmailIgnoreCase(email).orElseThrow();
        assertThat(account.getPasswordHash()).isNotEqualTo("StaffPass1");
        assertThat(passwordEncoder.matches("StaffPass1", account.getPasswordHash())).isTrue();
    }
}
