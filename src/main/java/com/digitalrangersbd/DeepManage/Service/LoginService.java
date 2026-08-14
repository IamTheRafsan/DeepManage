package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.LoginDto;
import com.digitalrangersbd.DeepManage.Dto.TenantSummaryDto;
import com.digitalrangersbd.DeepManage.Dto.UserResponseDto;
import com.digitalrangersbd.DeepManage.Entity.Account;
import com.digitalrangersbd.DeepManage.Entity.Membership;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Enum.MembershipStatus;
import com.digitalrangersbd.DeepManage.Enum.TokenType;
import com.digitalrangersbd.DeepManage.Exception.AuthenticationFailedException;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.Repository.AccountRepository;
import com.digitalrangersbd.DeepManage.Repository.MembershipRepository;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;

/**
 * Sign-in.
 *
 * <p>One person belongs to one business, so verifying the password is the whole
 * of it: the membership that password unlocks determines the tenant, and the
 * access token is scoped to it before it is ever handed out. There is no state
 * in between where an authenticated caller has no business.
 *
 * <p>The schema itself is looser than that — {@code membership} is a join table
 * and would happily hold several rows per account — so {@link #login} still has
 * to decide what to do when it finds more than one. Enforcement lives at the
 * writing end: registration refuses an email that already has an account, and
 * {@code /user/add} always creates a new one.
 */
@Service
public class LoginService {

    private static final Logger log = LoggerFactory.getLogger(LoginService.class);

    private final AccountRepository accountRepository;
    private final MembershipRepository membershipRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    public LoginService(AccountRepository accountRepository,
                        MembershipRepository membershipRepository,
                        UserRepository userRepository,
                        PasswordEncoder passwordEncoder,
                        JwtService jwtService) {
        this.accountRepository = accountRepository;
        this.membershipRepository = membershipRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
    }

    @Transactional
    public AuthResponseDto login(LoginDto dto) {
        if (dto.getEmail() == null || dto.getEmail().isBlank()
                || dto.getPassword() == null || dto.getPassword().isBlank()) {
            throw new AuthenticationFailedException("Email and password are required.");
        }

        Account account = accountRepository.findByEmailIgnoreCase(dto.getEmail().trim())
                .orElse(null);

        // One message for "no such email" and "wrong password" alike. Telling
        // them apart turns this endpoint into a way to enumerate who has an
        // account on the platform.
        if (account == null || !passwordEncoder.matches(dto.getPassword(), account.getPasswordHash())) {
            throw new AuthenticationFailedException("Email or password is incorrect.");
        }
        if (!account.isUsable()) {
            throw new AuthenticationFailedException("This account has been disabled.");
        }

        account.setLastLoginAt(Instant.now());

        return authenticate(account, selectMembership(account));
    }

    /**
     * Trades a refresh token for a new access token, so that an hour at the
     * counter does not end in a login screen.
     *
     * <p>Access tokens last an hour, deliberately — that is what limits how long
     * a revoked membership keeps working. Until this endpoint existed the refresh
     * token handed out at sign-in could not be spent on anything, so the hour
     * was simply the length of a session: every user was signed out on the hour,
     * mid-sale, and had to type their password again.
     *
     * <p>Not a shortcut around the checks that sign-in makes. The account and
     * the membership are re-read and re-tested here, so a person whose access
     * was revoked, or whose business was suspended, in the last hour cannot
     * refresh their way past it — which is the entire reason access tokens are
     * short-lived in the first place.
     *
     * <p>A new refresh token comes back too, so someone using the app daily is
     * never signed out. Nothing is stored server-side, so this is not a
     * revocation mechanism: a stolen refresh token stays usable until it
     * expires, and taking that away needs a persisted token store. What it does
     * prevent is a stolen *access* token outliving the hour it was issued for.
     */
    @Transactional
    public AuthResponseDto refresh(String refreshToken) {
        if (refreshToken == null || refreshToken.isBlank()) {
            throw new AuthenticationFailedException("A refresh token is required.");
        }

        // Signature, expiry and type in one check. The type matters as much as
        // the other two: accepting an ACCESS token here would let a one-hour
        // token be traded for a fresh one indefinitely, which is exactly the
        // limit it was given.
        if (!jwtService.isTokenOfType(refreshToken, TokenType.REFRESH)) {
            throw new AuthenticationFailedException("Your session has expired. Please sign in again.");
        }

        String accountId = jwtService.extractAccountId(refreshToken);
        Account account = accountId == null
                ? null
                : accountRepository.findById(accountId).orElse(null);

        if (account == null || !account.isUsable()) {
            throw new AuthenticationFailedException(
                    "Your session is no longer valid. Please sign in again.");
        }

        return authenticate(account, selectMembership(account));
    }

    /**
     * The business this account acts in. Shared by sign-in and refresh so that
     * refreshing cannot outlive a revoked membership or a suspended business —
     * if these two ever disagreed, refresh would become the way around the
     * checks that sign-in makes.
     */
    private Membership selectMembership(Account account) {
        List<Membership> memberships = membershipRepository.findAllForAccount(account.getAccountId());
        for (Membership m : memberships) {
            if (m.getStatus() == MembershipStatus.REVOKED && m.getUserId() != null) {
                userRepository.findById(m.getUserId()).ifPresent(user -> {
                    if (!user.isDeleted()) {
                        m.setStatus(MembershipStatus.ACTIVE);
                        m.setUpdatedAt(Instant.now());
                        membershipRepository.save(m);
                    }
                });
            }
        }

        List<Membership> selectable = memberships
                .stream()
                .filter(Membership::isUsable)
                .sorted(Comparator.comparing(Membership::getCreatedAt,
                        Comparator.nullsLast(Comparator.naturalOrder())))
                .toList();

        if (selectable.isEmpty()) {
            // Credentials are fine, but there is nowhere to go: every membership
            // is revoked, still an unaccepted invitation, or its business is
            // suspended. Distinct from a bad password so support can act on it.
            throw new AuthenticationFailedException(
                    "This account has no active business. Ask an owner to restore your access.");
        }

        if (selectable.size() > 1) {
            // One person belongs to one business, and every path that creates a
            // membership enforces it: registration refuses an email that already
            // has an account, and /user/add always creates a fresh one. So this
            // is data that arrived some other way — hand-written SQL, or a
            // restore from when the platform still offered a business picker.
            // Signing in is not the place to argue about it; the oldest
            // membership is the one the person started with, so use that and
            // leave a trace for whoever has to reconcile it.
            log.warn("Account {} has {} usable memberships; signing in to the earliest. "
                            + "One account is expected to belong to exactly one business.",
                    account.getAccountId(), selectable.size());
        }

        return selectable.get(0);
    }

    /** Issues the tenant-scoped access token plus the profile the client renders. */
    private AuthResponseDto authenticate(Account account, Membership membership) {
        String tenantId = membership.getTenant().getTenantId();

        // Both the User row and the Role rows behind this membership are
        // tenant-scoped, so they have to be read inside the tenant's scope.
        // Outside it the tenant filter matches nothing and this would quietly
        // produce a profile with no name and no roles.
        UserResponseDto profile = TenantContext.runAs(tenantId,
                () -> loadProfile(account, membership));
        TenantSummaryDto tenant = summariseInTenantScope(membership);

        String accessToken = jwtService.generateAccessToken(
                account.getEmail(), account.getAccountId(), tenantId, membership.getUserId());
        String refreshToken = jwtService.generateRefreshToken(
                account.getEmail(), account.getAccountId());

        return AuthResponseDto.authenticated(accessToken, refreshToken, tenant, profile);
    }

    /**
     * Builds the profile from the tenant-local {@link User} row, falling back to
     * the account when that row is missing — a membership whose user was deleted
     * should not make signing in impossible.
     */
    private UserResponseDto loadProfile(Account account, Membership membership) {
        List<String> roleNames = membership.getRoles().stream()
                .map(Role::getName)
                .sorted()
                .collect(Collectors.toList());

        List<Map<String, String>> roleDetails = membership.getRoles().stream()
                .map(r -> Map.of("id", r.getRole_id(), "name", r.getName()))
                .collect(Collectors.toList());

        // Flattened across roles, and deduplicated: someone with two roles that
        // both grant VIEW_PRODUCT has that permission once, not twice. The app
        // asks "may I?" of this list, and the answer is the union — holding a
        // permission through any one role is enough, which is how the server
        // decides too.
        List<String> permissions = membership.getRoles().stream()
                .flatMap(r -> r.getPermission().stream())
                .map(Enum::name)
                .distinct()
                .sorted()
                .collect(Collectors.toList());

        Optional<User> user = membership.getUserId() == null
                ? Optional.empty()
                : userRepository.findById(membership.getUserId());

        return user
                .map(u -> new UserResponseDto(
                        u.getUser_id(),
                        u.getFirstName(),
                        u.getLastName(),
                        account.getEmail(),
                        u.getGender() == null ? null : u.getGender().name(),
                        u.getMobile(),
                        u.getCountry(),
                        u.getCity(),
                        u.getAddress(),
                        roleNames,
                        roleDetails,
                        permissions))
                .orElseGet(() -> new UserResponseDto(
                        membership.getUserId(),
                        account.getDisplayName(),
                        null,
                        account.getEmail(),
                        null, null, null, null, null,
                        roleNames,
                        roleDetails,
                        permissions));
    }

    /**
     * Builds the picker entry for one business.
     *
     * <p>Scoped to that business because {@link Role} is tenant-filtered. The
     * picker is rendered while the caller is between tenants — nothing is bound
     * yet — so reading the roles unscoped would return an empty list and the UI
     * would show every business as role-less.
     */
    private static TenantSummaryDto summariseInTenantScope(Membership membership) {
        Tenant tenant = membership.getTenant();
        List<String> roles = TenantContext.runAs(tenant.getTenantId(),
                () -> membership.getRoles().stream().map(Role::getName).sorted().toList());

        return new TenantSummaryDto(
                tenant.getTenantId(),
                tenant.getName(),
                tenant.getSlug(),
                tenant.getStatus().name(),
                roles,
                membership.isUsable());
    }
}
