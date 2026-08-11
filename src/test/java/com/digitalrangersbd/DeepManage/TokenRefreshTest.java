package com.digitalrangersbd.DeepManage;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Dto.UserDto;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Enum.Gender;
import com.digitalrangersbd.DeepManage.Enum.TenantStatus;
import com.digitalrangersbd.DeepManage.Enum.TokenType;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Exception.AuthenticationFailedException;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.RoleRepository;
import com.digitalrangersbd.DeepManage.Repository.TenantRepository;
import com.digitalrangersbd.DeepManage.Service.LoginService;
import com.digitalrangersbd.DeepManage.Service.RegistrationService;
import com.digitalrangersbd.DeepManage.Service.UserService;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.test.context.ActiveProfiles;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.function.Supplier;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * A session must survive longer than one access token.
 *
 * <p>Access tokens last an hour on purpose — that is the window in which a
 * revoked membership keeps working — and the refresh token handed out at sign-in
 * was, until this endpoint existed, unspendable. The effect was that everyone
 * was signed out on the hour, mid-sale, and had to retype their password.
 *
 * <p>What the tests below actually guard is the other half: refresh must not
 * become a way around the checks sign-in makes. If it re-issued a token from the
 * refresh token alone, the one-hour expiry would stop meaning anything, because
 * revoking someone's access would no longer take effect at all.
 */
@SpringBootTest
@ActiveProfiles("test")
class TokenRefreshTest {

    @Autowired RegistrationService registrationService;
    @Autowired LoginService loginService;
    @Autowired UserService userService;
    @Autowired JwtService jwtService;
    @Autowired RoleRepository roleRepository;
    @Autowired TenantRepository tenantRepository;

    @AfterEach
    void clearContext() {
        TenantContext.clear();
        UserContext.clear();
    }

    // ── Fixtures ────────────────────────────────────────────────────────────

    private record Owner(String tenantId, String userId, AuthResponseDto session) {}

    private Owner registerBusiness() {
        RegisterDto dto = new RegisterDto();
        dto.setEmail("owner-" + UUID.randomUUID() + "@test.com");
        dto.setPassword("OwnerPass1");
        dto.setDisplayName("The Owner");
        dto.setBusinessName("Shop " + UUID.randomUUID());

        AuthResponseDto response = registrationService.register(dto);
        String token = response.accessToken();
        return new Owner(jwtService.extractTenantId(token),
                jwtService.extractUserId(token), response);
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

    private User createStaff(Owner owner, String email) {
        String roleId = ownerRoleId(owner);
        UserDto dto = new UserDto();
        dto.setFirstName("Employee");
        dto.setLastName("One");
        dto.setEmail(email);
        dto.setPassword("StaffPass1");
        dto.setGender(Gender.MALE);
        dto.setRole_id(Set.of(roleId));
        return asOwner(owner, () -> userService.createUser(dto));
    }

    // ── Tests ───────────────────────────────────────────────────────────────

    /**
     * The refresh token issued at sign-in has to be spendable. It was handed out
     * from the first day of multi-tenancy and there was nothing to spend it on.
     */
    @Test
    void aRefreshTokenBuysAWorkingAccessToken() {
        Owner owner = registerBusiness();

        AuthResponseDto refreshed = loginService.refresh(owner.session().refreshToken());

        assertThat(refreshed.accessToken()).isNotNull();
        assertThat(jwtService.isTokenOfType(refreshed.accessToken(), TokenType.ACCESS)).isTrue();
    }

    /**
     * The new access token has to be scoped to the same business and the same
     * person. A refresh token carries no tenant, so both are re-derived from the
     * membership — and getting that wrong would either break every tenant-scoped
     * query or, worse, point the session at somebody else's data.
     */
    @Test
    void theNewAccessTokenIsScopedToTheSameBusinessAndUser() {
        Owner owner = registerBusiness();

        String accessToken = loginService.refresh(owner.session().refreshToken()).accessToken();

        assertThat(jwtService.extractTenantId(accessToken)).isEqualTo(owner.tenantId());
        assertThat(jwtService.extractUserId(accessToken)).isEqualTo(owner.userId());
    }

    /**
     * A fresh refresh token comes back too, so somebody using the app daily is
     * never signed out — the point of the whole exercise.
     */
    @Test
    void refreshingAlsoRenewsTheRefreshToken() {
        Owner owner = registerBusiness();

        AuthResponseDto refreshed = loginService.refresh(owner.session().refreshToken());

        assertThat(refreshed.refreshToken()).isNotNull();
        assertThat(jwtService.isTokenOfType(refreshed.refreshToken(), TokenType.REFRESH)).isTrue();
        // Chainable: the token that comes back has to work in turn, or the
        // session still dies — just one refresh later than before.
        assertThat(loginService.refresh(refreshed.refreshToken()).accessToken()).isNotNull();
    }

    /**
     * An access token must not be accepted here. If it were, the one-hour expiry
     * would be decorative: any expiring access token could be traded for another,
     * forever, and revoking someone's access would never take effect.
     */
    @Test
    void anAccessTokenCannotBeUsedAsARefreshToken() {
        Owner owner = registerBusiness();

        assertThatThrownBy(() -> loginService.refresh(owner.session().accessToken()))
                .isInstanceOf(AuthenticationFailedException.class);
    }

    /** Nonsense and tampering are rejected, not parsed for whatever they claim. */
    @Test
    void aTokenThisServerDidNotSignIsRejected() {
        assertThatThrownBy(() -> loginService.refresh("not.a.token"))
                .isInstanceOf(AuthenticationFailedException.class);
        assertThatThrownBy(() -> loginService.refresh(""))
                .isInstanceOf(AuthenticationFailedException.class);
        assertThatThrownBy(() -> loginService.refresh(null))
                .isInstanceOf(AuthenticationFailedException.class);
    }

    /**
     * The reason access tokens are short-lived at all. Someone removed from the
     * business keeps a valid refresh token in their phone for weeks; if it still
     * bought access tokens, revoking them would achieve nothing.
     */
    @Test
    void aRemovedStaffMemberCannotRefreshTheirWayBackIn() {
        Owner owner = registerBusiness();
        String email = "staff-" + UUID.randomUUID() + "@test.com";
        User staff = createStaff(owner, email);

        com.digitalrangersbd.DeepManage.Dto.LoginDto login =
                new com.digitalrangersbd.DeepManage.Dto.LoginDto();
        login.setEmail(email);
        login.setPassword("StaffPass1");
        String staffRefreshToken = loginService.login(login).refreshToken();

        asOwner(owner, () -> userService.deleteUser(staff.getUser_id()));

        assertThatThrownBy(() -> loginService.refresh(staffRefreshToken))
                .isInstanceOf(AuthenticationFailedException.class);
    }

    /**
     * Suspending a business has to stop its sessions too, not just its next
     * sign-in — otherwise a suspended shop keeps trading for as long as anyone
     * keeps refreshing.
     */
    @Test
    void aSuspendedBusinessCannotBeRefreshedInto() {
        Owner owner = registerBusiness();

        Tenant tenant = tenantRepository.findById(owner.tenantId()).orElseThrow();
        tenant.setStatus(TenantStatus.SUSPENDED);
        tenantRepository.save(tenant);

        assertThatThrownBy(() -> loginService.refresh(owner.session().refreshToken()))
                .isInstanceOf(AuthenticationFailedException.class);
    }
}
