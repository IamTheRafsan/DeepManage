package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.AuthResponseDto;
import com.digitalrangersbd.DeepManage.Dto.RegisterDto;
import com.digitalrangersbd.DeepManage.Entity.Account;
import com.digitalrangersbd.DeepManage.Entity.Membership;
import com.digitalrangersbd.DeepManage.Entity.Outlet;
import com.digitalrangersbd.DeepManage.Entity.PaymentType;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.ShopSettings;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Entity.Warehouse;
import com.digitalrangersbd.DeepManage.Enum.AccountStatus;
import com.digitalrangersbd.DeepManage.Enum.ActiveStatus;
import com.digitalrangersbd.DeepManage.Enum.Gender;
import com.digitalrangersbd.DeepManage.Enum.MembershipStatus;
import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionStatus;
import com.digitalrangersbd.DeepManage.Enum.SubscriptionTier;
import com.digitalrangersbd.DeepManage.Enum.TenantStatus;
import com.digitalrangersbd.DeepManage.Exception.AuthenticationFailedException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.JWT.JwtService;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.Repository.AccountRepository;
import com.digitalrangersbd.DeepManage.Repository.MembershipRepository;
import com.digitalrangersbd.DeepManage.Repository.OutletRepository;
import com.digitalrangersbd.DeepManage.Repository.PaymentTypeRepository;
import com.digitalrangersbd.DeepManage.Repository.RoleRepository;
import com.digitalrangersbd.DeepManage.Repository.ShopSettingsRepository;
import com.digitalrangersbd.DeepManage.Repository.TenantRepository;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import com.digitalrangersbd.DeepManage.Repository.WarehouseRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.text.Normalizer;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Locale;
import java.util.Set;
import java.util.UUID;
import java.util.regex.Pattern;

/**
 * Self-serve business registration.
 *
 * <p>One transaction provisions everything a new business needs to be usable
 * immediately: Tenant → Account → owner Role → Membership → User →
 * ShopSettings → default Warehouse. If any step fails the whole thing rolls
 * back and the caller gets a clean error.
 */
@Service
public class RegistrationService {

    private static final Pattern NON_SLUG = Pattern.compile("[^a-z0-9]+");

    private final TenantRepository tenantRepository;
    private final AccountRepository accountRepository;
    private final MembershipRepository membershipRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final ShopSettingsRepository shopSettingsRepository;
    private final WarehouseRepository warehouseRepository;
    private final OutletRepository outletRepository;
    private final PaymentTypeRepository paymentTypeRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final TransactionTemplate transactionTemplate;

    public RegistrationService(TenantRepository tenantRepository,
                                AccountRepository accountRepository,
                                MembershipRepository membershipRepository,
                                RoleRepository roleRepository,
                                UserRepository userRepository,
                                ShopSettingsRepository shopSettingsRepository,
                                WarehouseRepository warehouseRepository,
                                OutletRepository outletRepository,
                                PaymentTypeRepository paymentTypeRepository,
                                PasswordEncoder passwordEncoder,
                                JwtService jwtService,
                                TransactionTemplate transactionTemplate) {
        this.tenantRepository = tenantRepository;
        this.accountRepository = accountRepository;
        this.membershipRepository = membershipRepository;
        this.roleRepository = roleRepository;
        this.userRepository = userRepository;
        this.shopSettingsRepository = shopSettingsRepository;
        this.warehouseRepository = warehouseRepository;
        this.outletRepository = outletRepository;
        this.paymentTypeRepository = paymentTypeRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.transactionTemplate = transactionTemplate;
    }

    /**
     * Deliberately <em>not</em> {@code @Transactional}.
     *
     * <p>Hibernate reads the tenant identifier from the resolver once, when the
     * session opens — not per statement. {@code @Transactional} here would open
     * that session on method entry, before the body had a chance to establish
     * the new tenant, and every row would be written under the {@code UNSCOPED}
     * sentinel instead of the business being created. So the tenant is bound
     * first and the transaction opened inside it, via {@link TransactionTemplate}.
     *
     * <p>The ordering is the whole point and it is easy to reintroduce: adding
     * {@code @Transactional} to this method, or extracting the body into another
     * transactional bean called from outside {@code runAs}, breaks signup in a
     * way no unit test on an empty schema will notice.
     */
    public AuthResponseDto register(RegisterDto dto) {
        String email = dto.getEmail().trim().toLowerCase(Locale.ROOT);

        if (accountRepository.findByEmailIgnoreCase(email).isPresent()) {
            throw new DuplicateResourceException(
                    "An account with email '" + email + "' is already registered. Please sign in or use a different email.");
        }

        String phone = dto.getPhoneNumber().trim().replaceAll("[^0-9+]", "");
        if (phone.startsWith("+880")) {
            phone = phone.substring(3);
        } else if (phone.startsWith("880")) {
            phone = phone.substring(2);
        }

        if (accountRepository.findByPhoneNumber(phone).isPresent() ||
            accountRepository.findByPhoneNumber("0" + phone).isPresent() ||
            accountRepository.findByPhoneNumber("+88" + phone).isPresent()) {
            throw new DuplicateResourceException(
                    "An account with phone number '" + dto.getPhoneNumber() + "' is already registered.");
        }

        dto.setPhoneNumber(phone);

        String tenantId = UUID.randomUUID().toString();
        return TenantContext.runAs(tenantId,
                () -> transactionTemplate.execute(status -> provision(dto, email, tenantId)));
    }

    /** Everything signup creates, in one transaction, under an already-bound tenant. */
    private AuthResponseDto provision(RegisterDto dto, String email, String tenantId) {
        // ── Tenant ────────────────────────────────────────────────────────────
        String slug = uniqueSlug(dto.getBusinessName(), tenantId);

        Tenant tenant = new Tenant();
        tenant.setTenantId(tenantId);
        tenant.setName(dto.getBusinessName().trim());
        tenant.setSlug(slug);
        tenant.setStatus(TenantStatus.TRIAL);
        tenant.setPlan("STANDARD");
        tenant.setSubscriptionTier(SubscriptionTier.PROFESSIONAL);
        tenant.setSubscriptionStatus(SubscriptionStatus.ACTIVE);
        tenant.setSubscriptionExpiresAt(Instant.now().plus(30, ChronoUnit.DAYS));
        tenant.setSetup(0);
        tenant.setCreatedAt(Instant.now());
        tenant.setUpdatedAt(Instant.now());
        tenantRepository.save(tenant);

        // ── Account ───────────────────────────────────────────────────────────
        Account account = new Account();
        account.setAccountId(UUID.randomUUID().toString());
        account.setEmail(email);
        account.setPasswordHash(passwordEncoder.encode(dto.getPassword()));
        account.setDisplayName(dto.getDisplayName().trim());
        if (dto.getPhoneNumber() != null && !dto.getPhoneNumber().isBlank()) {
            account.setPhoneNumber(dto.getPhoneNumber().trim());
        }
        account.setStatus(AccountStatus.ACTIVE);
        account.setEmailVerified(false);
        account.setCreatedAt(Instant.now());
        account.setUpdatedAt(Instant.now());
        accountRepository.save(account);

        // ── Owner role + User + Membership (all tenant-scoped) ────────────────
        // created_date/created_time are NOT NULL on every legacy table and there
        // is no @PrePersist anywhere — each service stamps them by hand. One
        // timestamp for the whole transaction, so a business's seed rows share it.
        LocalDate today = LocalDate.now();
        LocalTime now = LocalTime.now();

        Role ownerRole = new Role();
        ownerRole.setName("Owner");
        ownerRole.setSystemRole(true);
        ownerRole.setPermission(EnumSet.allOf(Permission.class));
        ownerRole.setCreated_date(today);
        ownerRole.setCreated_time(now);
        roleRepository.save(ownerRole);

        // Customer and Supplier are system roles with no app permissions —
        // they exist solely to tag users as external parties so the purchase
        // and sale screens can filter their dropdowns correctly.
        Role customerRole = new Role();
        customerRole.setName("Customer");
        customerRole.setSystemRole(true);
        customerRole.setPermission(EnumSet.noneOf(Permission.class));
        customerRole.setCreated_date(today);
        customerRole.setCreated_time(now);
        roleRepository.save(customerRole);

        Role supplierRole = new Role();
        supplierRole.setName("Supplier");
        supplierRole.setSystemRole(true);
        supplierRole.setPermission(EnumSet.noneOf(Permission.class));
        supplierRole.setCreated_date(today);
        supplierRole.setCreated_time(now);
        roleRepository.save(supplierRole);

        User user = new User();
        user.setFirstName(dto.getDisplayName().trim());
        user.setPassword(""); // login is via Account; this field is legacy
        user.setGender(Gender.MALE); // default; owner can update in settings
        if (dto.getPhoneNumber() != null && !dto.getPhoneNumber().isBlank()) {
            user.setMobile(dto.getPhoneNumber().trim());
        }
        user.setCreated_date(today);
        user.setCreated_time(now);
        userRepository.save(user);

        Membership membership = new Membership();
        membership.setAccount(account);
        membership.setTenant(tenant);
        membership.setUserId(user.getUser_id());
        membership.setStatus(MembershipStatus.ACTIVE);
        membership.setRoles(Set.of(ownerRole));
        membership.setCreatedAt(Instant.now());
        membership.setUpdatedAt(Instant.now());
        membershipRepository.save(membership);

        ShopSettings settings = new ShopSettings();
        settings.setShopName(dto.getBusinessName().trim());
        settings.setEmail(email);
        if (dto.getPhoneNumber() != null && !dto.getPhoneNumber().isBlank()) {
            settings.setContactNumber(dto.getPhoneNumber().trim());
        }
        settings.setCreated_date(today);
        settings.setCreated_time(now);
        shopSettingsRepository.save(settings);

        // email/mobile/area are NOT NULL on warehouse and outlet. Seeded from
        // the account email and phone number if available — editable from settings afterwards.
        String seedMobile = (dto.getPhoneNumber() != null && !dto.getPhoneNumber().isBlank())
                ? dto.getPhoneNumber().trim()
                : "";

        Warehouse warehouse = new Warehouse();
        warehouse.setName("Main Warehouse");
        warehouse.setStatus(ActiveStatus.ACTIVE);
        warehouse.setEmail(email);
        warehouse.setMobile(seedMobile);
        warehouse.setArea("");
        warehouse.setCreated_date(today);
        warehouse.setCreated_time(now);
        warehouseRepository.save(warehouse);

        // Without an outlet and a payment type a new business cannot record a
        // sale at all, so both are provisioned rather than left to the owner.
        Outlet outlet = new Outlet();
        outlet.setName("Main Outlet");
        outlet.setStatus(ActiveStatus.ACTIVE);
        outlet.setEmail(email);
        outlet.setMobile(seedMobile);
        outlet.setArea("");
        outlet.setWarehouse(warehouse);
        outlet.setCreated_date(today);
        outlet.setCreated_time(now);
        outletRepository.save(outlet);

        PaymentType cash = new PaymentType();
        cash.setName("Cash");
        cash.setCreated_date(today);
        cash.setCreated_time(now);
        cash.setUpdated_date(today);
        cash.setUpdated_time(now);
        paymentTypeRepository.save(cash);

        String accessToken = jwtService.generateAccessToken(
                account.getEmail(), account.getAccountId(), tenantId, user.getUser_id());
        String refreshToken = jwtService.generateRefreshToken(
                account.getEmail(), account.getAccountId());

        return AuthResponseDto.authenticated(accessToken, refreshToken, null, null);
    }

    /**
     * Derives a URL-safe slug from the business name, appending a short suffix
     * from the tenant UUID when the plain slug is already taken.
     */
    private String uniqueSlug(String businessName, String tenantId) {
        String base = NON_SLUG.matcher(
                Normalizer.normalize(businessName.toLowerCase(Locale.ROOT), Normalizer.Form.NFD)
                        .replaceAll("\\p{M}", ""))
                .replaceAll("-")
                .replaceAll("^-+|-+$", "");
        if (base.isBlank()) base = "business";
        if (base.length() > 30) base = base.substring(0, 30);

        String candidate = base;
        if (!tenantRepository.existsBySlug(candidate)) return candidate;

        // Append first 6 hex chars of the tenant UUID (no dashes) as a tiebreaker.
        candidate = base + "-" + tenantId.replace("-", "").substring(0, 6);
        if (!tenantRepository.existsBySlug(candidate)) return candidate;

        // Extremely unlikely second collision: use the full short UUID segment.
        return base + "-" + tenantId.replace("-", "").substring(0, 12);
    }
}
