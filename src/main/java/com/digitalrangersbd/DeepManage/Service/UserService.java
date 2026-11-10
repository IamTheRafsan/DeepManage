package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.*;
import com.digitalrangersbd.DeepManage.Entity.Account;
import com.digitalrangersbd.DeepManage.Entity.Membership;
import com.digitalrangersbd.DeepManage.Entity.Outlet;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.Tenant;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Entity.Warehouse;
import com.digitalrangersbd.DeepManage.Enum.AccountStatus;
import com.digitalrangersbd.DeepManage.Enum.MembershipStatus;
import com.digitalrangersbd.DeepManage.Enum.UserType;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.Exception.ResourceNotFoundException;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.AccountRepository;
import com.digitalrangersbd.DeepManage.Repository.MembershipRepository;
import com.digitalrangersbd.DeepManage.Repository.OutletRepository;
import com.digitalrangersbd.DeepManage.Repository.RoleRepository;
import com.digitalrangersbd.DeepManage.Repository.TenantRepository;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import com.digitalrangersbd.DeepManage.Repository.WarehouseRepository;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
@Transactional
public class UserService {

    private final UserRepository userRepository;

    private final RoleAuthorization roleAuthorization;

    private final RoleRepository roleRepository;

    private final WarehouseRepository warehouseRepository;

    private final OutletRepository outletRepository;

    private final PasswordEncoder passwordEncoder;

    private final AccountRepository accountRepository;

    private final MembershipRepository membershipRepository;

    private final TenantRepository tenantRepository;

    public UserService(UserRepository userRepository, RoleAuthorization roleAuthorization, RoleRepository roleRepository, WarehouseRepository warehouseRepository, OutletRepository outletRepository, PasswordEncoder passwordEncoder, AccountRepository accountRepository, MembershipRepository membershipRepository, TenantRepository tenantRepository) {
        this.userRepository = userRepository;
        this.roleAuthorization = roleAuthorization;
        this.roleRepository = roleRepository;
        this.warehouseRepository = warehouseRepository;
        this.outletRepository = outletRepository;
        this.passwordEncoder = passwordEncoder;
        this.accountRepository = accountRepository;
        this.membershipRepository = membershipRepository;
        this.tenantRepository = tenantRepository;
    }

    //Mapper for response
    private UserDataResponseDto mapToUserResponseDto(User user) {
        return new UserDataResponseDto(
                user.getUser_id(),
                user.getFirstName(),
                user.getLastName(),
                user.getEmail(),
                user.getGender().name(),
                String.valueOf(user.getMobile()),
                user.getCountry(),
                user.getCity(),
                user.getAddress(),
                user.getRole()
                        .stream()
                        .map(Role::getName)
                        .toList(),
                user.getWarehouse() != null
                        ? user.getWarehouse().stream().map(Warehouse::getId).toList()
                        : List.of(),
                user.getOutlet() != null
                        ? user.getOutlet().stream().map(Outlet::getId).toList()
                        : List.of(),
                user.getUserType() != null ? user.getUserType().name() : null,
                user.isDeleted(),
                user.getCreated_date(),
                user.getCreated_time(),
                user.getUpdated_date(),
                user.getUpdated_time()
        );
    }


    //Create a user in the database
    public User createUser(UserDto dto) {

        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasCreateUserPermission(userId)) {
            throw new SecurityException("User does not have permission to create users");
        }

        String loginEmail = dto.getEmail().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(dto.getEmail()) || accountRepository.existsByEmailIgnoreCase(loginEmail)) {
            throw new DuplicateResourceException("An account with email '" + dto.getEmail() + "' is already registered. Please use a different email.");
        }
        if (dto.getMobile() != null && !dto.getMobile().isBlank()
                && userRepository.existsByMobile(dto.getMobile())) {
            throw new DuplicateResourceException("A user with mobile number '" + dto.getMobile() + "' is already registered.");
        }

        User user = new User();

            user.setFirstName(dto.getFirstName());
            user.setLastName(dto.getLastName());
            user.setEmail(dto.getEmail());
            user.setGender(dto.getGender());
            user.setMobile(dto.getMobile());
            user.setCountry(dto.getCountry());
            user.setCity(dto.getCity());
            user.setAddress(dto.getAddress());

            //Put the password in database after encryption
            String encodedPassword = passwordEncoder.encode(dto.getPassword());
            user.setPassword(encodedPassword);

            //Getting the roles for user
            Set<Role> roleSet = new HashSet<>();
            for (String roleId : dto.getRole_id()) {
                Role role = roleRepository.findById(roleId)
                        .orElseThrow(() -> new ResourceNotFoundException("Role not found with ID: " + roleId));
                roleSet.add(role);
            }
            user.setRole(roleSet);

            // Infer userType from the assigned roles so the purchase/sale
            // screens can filter their dropdowns by userType.
            boolean hasCustomer = roleSet.stream().anyMatch(r -> "Customer".equalsIgnoreCase(r.getName()));
            boolean hasSupplier = roleSet.stream().anyMatch(r -> "Supplier".equalsIgnoreCase(r.getName()));
            if (hasCustomer) {
                user.setUserType(UserType.CUSTOMER);
            } else if (hasSupplier) {
                user.setUserType(UserType.SUPPLIER);
            } else {
                user.setUserType(UserType.STAFF);
            }

            //Getting the warehouse for user
            if (dto.getWarehouse() != null) {
                Set<Warehouse> warehouseSet = new HashSet<>();
                for (Long warehouseId : dto.getWarehouse()) {
                    Warehouse warehouse = warehouseRepository.findById(warehouseId)
                            .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found with ID: " + warehouseId));
                    warehouseSet.add(warehouse);
                }
                user.setWarehouse(warehouseSet);
            }

            //Getting the outlet for users
            if (dto.getOutlet() != null) {
                Set<Outlet> outletSet = new HashSet<>();
                for (Long outletId : dto.getOutlet()) {
                    Outlet outlet = outletRepository.findById(outletId)
                            .orElseThrow(() -> new ResourceNotFoundException("Outlet not found with ID: " + outletId));
                    outletSet.add(outlet);
                }
                user.setOutlet(outletSet);
            }

            User currentUser = userRepository.findById(userId)
                    .orElseThrow(() -> new RuntimeException("User not found"));
            user.setCreated_by_name(currentUser.getFirstName() + " " + currentUser.getLastName());


            user.setCreated_date(LocalDate.now());
            user.setCreated_time(LocalTime.now());
            user.setUpdated_date(LocalDate.now());
            user.setUpdated_time(LocalTime.now());

            User saved = userRepository.save(user);
            provisionSignIn(saved, loginEmail, dto.getPassword(), roleSet);
            return saved;
    }

    /**
     * Gives a newly created staff member a way to actually sign in.
     *
     * <p>Sign-in authenticates against {@code account}, and permissions are read
     * from {@code membership} — the tenant-local {@code User} row is neither.
     * Creating only the user row (all this method used to do) produced a person
     * who existed in the business, appeared in its user list, and was rejected
     * at {@code /auth/login} with "Email or password is incorrect", with no way
     * to tell from the outside what was wrong.
     *
     * <p>The business is taken from {@link TenantContext} — that is, from the
     * signed-in owner's own access token, already bound by the auth filter. It
     * is deliberately not derived from the email address: an email domain says
     * nothing about who owns it (anyone can sign up as {@code x@gmail.com}), and
     * email is mutable while a tenant id must not be. The consequence is that
     * whoever calls this endpoint decides which business the new person joins,
     * which is exactly what {@code hasCreateUserPermission} above gates.
     *
     * <p>Roles are shared with the user row on purpose: {@code Role} is
     * tenant-scoped, so a role granted here cannot leak across businesses, and
     * keeping one set avoids a person whose menu and whose permissions disagree.
     */
    private void provisionSignIn(User user, String loginEmail, String rawPassword, Set<Role> roles) {
        String tenantId = TenantContext.requireTenantId();
        Tenant tenant = tenantRepository.findById(tenantId)
                .orElseThrow(() -> new ResourceNotFoundException("Business not found: " + tenantId));

        Instant now = Instant.now();

        Account account = new Account();
        account.setAccountId(UUID.randomUUID().toString());
        account.setEmail(loginEmail);
        // Hashed independently of User.password. The two are not kept in sync by
        // anything, and only this one is ever checked at sign-in.
        account.setPasswordHash(passwordEncoder.encode(rawPassword));
        account.setDisplayName((user.getFirstName() + " " + user.getLastName()).trim());
        if (user.getMobile() != null && !user.getMobile().isBlank()) {
            account.setPhoneNumber(user.getMobile().trim());
        }
        account.setStatus(AccountStatus.ACTIVE);
        account.setEmailVerified(false);
        account.setCreatedAt(now);
        account.setUpdatedAt(now);
        accountRepository.save(account);

        Membership membership = new Membership();
        membership.setAccount(account);
        membership.setTenant(tenant);
        membership.setUserId(user.getUser_id());
        membership.setStatus(MembershipStatus.ACTIVE);
        membership.setRoles(new HashSet<>(roles));
        membership.setCreatedAt(now);
        membership.setUpdatedAt(now);
        membershipRepository.save(membership);
    }

    //Get all users
    public Page<UserDataResponseDto> getAllUser(String searchQuery, boolean showDeleted, Pageable pageable) {

        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewUserPermission(userId)) {
            throw new SecurityException("User does not have permission to view users");
        }

        Page<User> usersPage;
        if (searchQuery != null && !searchQuery.trim().isEmpty()) {
            usersPage = userRepository.searchUsers(searchQuery.trim(), showDeleted, pageable);
        } else {
            usersPage = userRepository.findByDeleted(showDeleted, pageable);
        }
        return usersPage.map(this::mapToUserResponseDto);
    }


    //Get Users by id
    public Optional<UserDataResponseDto> getUserById(String id) {

        String userId = UserContext.getUserId();
        if (!id.equals(userId) && !roleAuthorization.hasViewUserPermission(userId)) {
            throw new SecurityException("User does not have permission to view users");
        } else {
            return userRepository.findById(id)
                    .map(this::mapToUserResponseDto);
        }
    }

    //Update user
    public User updateUser(String id, UserUpdateDto dto) {

        String userId = UserContext.getUserId();
        User existingUser = userRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("User not found with id " + id));

        if (!roleAuthorization.hasUpdateUserPermission(userId)) {
            throw new SecurityException("User does not have permission to update users");
        }
        //Check if email already exists
        if (dto.getEmail() != null && !dto.getEmail().equals(existingUser.getEmail())) {
            Optional<User> userWithSameEmail = userRepository.findByEmail(dto.getEmail());
            if (userWithSameEmail.isPresent() && !userWithSameEmail.get().getUser_id().equals(id)) {
                throw new RuntimeException("Email already exists: " + dto.getEmail());
            }
        }
        //Check if mobile already exists
        if (dto.getMobile() != null && !dto.getMobile().equals(existingUser.getMobile())) {
            Optional<User> userWithSameMobile = userRepository.findByMobile(dto.getMobile());
            if (userWithSameMobile.isPresent() && !userWithSameMobile.get().getUser_id().equals(id)) {
                throw new RuntimeException("Mobile already exists: " + dto.getMobile());
            }
        }
        return Optional.of(existingUser)
                .map(user -> {
                    if (dto.getFirstName() != null) user.setFirstName(dto.getFirstName());
                    if (dto.getLastName() != null) user.setLastName(dto.getLastName());
                    if (dto.getEmail() != null) user.setEmail(dto.getEmail());
                    if (dto.getGender() != null) user.setGender(dto.getGender());
                    if (dto.getMobile() != null) user.setMobile(dto.getMobile());
                    if (dto.getCountry() != null) user.setCountry(dto.getCountry());
                    if (dto.getCity() != null) user.setCity(dto.getCity());
                    if (dto.getAddress() != null) user.setAddress(dto.getAddress());

                    //Encode password
                    if (dto.getPassword() != null) {
                        String encodedPassword = passwordEncoder.encode(dto.getPassword());
                        user.setPassword(encodedPassword);
                    }

                    //Update the roles
                    if (dto.getRole_id() != null && !dto.getRole_id().isEmpty()) {
                        Set<Role> roleSet = new HashSet<>();
                        for (String roleId : dto.getRole_id()) {
                            Role role = roleRepository.findById(roleId)
                                    .orElseThrow(() -> new RuntimeException("Role not found: " + roleId));
                            roleSet.add(role);
                        }
                        user.setRole(roleSet);
                        // The line above alone changes nothing about what this
                        // person may do. Every permission check reads
                        // Membership.roles — JwtAuthFilter builds the request's
                        // authorities from it and RoleAuthorization queries it
                        // directly — and nothing anywhere reads User.role. So a
                        // promotion or demotion that stopped here was reported as
                        // saved, showed the new role in the user list, and left
                        // the person with exactly the access they had before.
                        syncMembershipRoles(id, roleSet);

                        // Re-infer userType so purchase/sale dropdowns stay correct.
                        boolean isCustomer = roleSet.stream().anyMatch(r -> "Customer".equalsIgnoreCase(r.getName()));
                        boolean isSupplier = roleSet.stream().anyMatch(r -> "Supplier".equalsIgnoreCase(r.getName()));
                        if (isCustomer) {
                            user.setUserType(UserType.CUSTOMER);
                        } else if (isSupplier) {
                            user.setUserType(UserType.SUPPLIER);
                        } else {
                            user.setUserType(UserType.STAFF);
                        }
                    }

                    //Update the warehosue
                    if (dto.getWarehouse() != null && !dto.getWarehouse().isEmpty()) {
                        Set<Warehouse> warehouseSet = new HashSet<>();

                        for (Long warehouseId : dto.getWarehouse()) {
                            Warehouse warehouse = warehouseRepository.findById(warehouseId)
                                    .orElseThrow(() -> new RuntimeException("Warehouse not found" + warehouseId));
                            warehouseSet.add(warehouse);
                        }
                        user.setWarehouse(warehouseSet);
                    }

                    //Update the outlets
                    if (dto.getOutlet() != null && !dto.getOutlet().isEmpty()) {
                        Set<Outlet> outletSet = new HashSet<>();

                        for (Long outletId : dto.getOutlet()) {
                            Outlet outlet = outletRepository.findById(outletId)
                                    .orElseThrow(() -> new RuntimeException("Outlet not found" + outletId));
                            outletSet.add(outlet);
                        }
                        user.setOutlet(outletSet);
                    }

                    user.setUpdated_by_id(userId);
                    User currentUser = userRepository.findById(userId)
                            .orElseThrow(() -> new RuntimeException("User not found"));
                    user.setUpdated_by_name(currentUser.getFirstName() + " " + currentUser.getLastName());

                    user.setUpdated_date(LocalDate.now());
                    user.setUpdated_time(LocalTime.now());

                    syncAccount(id, dto.getEmail(), dto.getPassword());

                    return userRepository.save(user);
                })
                .orElseThrow(() -> new RuntimeException("User not found with id " + id));

    }

    //Delete user
    public User deleteUser(String id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasDeleteUserPermission(userId)){
            throw new SecurityException("User does not have permission to delete users");
        }
        // Deleting now withdraws sign-in as well, so deleting yourself would lock
        // you out of your own business with no way back in — the shop may have no
        // second owner to undo it.
        if (id.equals(userId)) {
            throw new BusinessValidationException("You cannot delete your own user.");
        }
        return userRepository.findById(id)
                .map(user -> {
                    User currentUser = userRepository.findById(userId)
                            .orElseThrow(() -> new RuntimeException("User not found"));

                    user.setDeleted(true);
                    user.setDeletedById(userId);
                    user.setDeletedByName(currentUser.getFirstName() + " " + currentUser.getLastName());
                    user.setDeletedDate(LocalDate.now());
                    user.setDeletedTime(LocalTime.now());

                    // Withdraw the membership too. The deleted flag is only read
                    // by this service's own queries; authentication goes through
                    // membership, so without this a "deleted" person could still
                    // sign in and keep working as if nothing had happened.
                    // REVOKED rather than a row delete, so audit trails that name
                    // them still resolve.
                    membershipRepository.findForUserAndTenant(id, TenantContext.requireTenantId())
                            .ifPresent(membership -> {
                                membership.setStatus(MembershipStatus.REVOKED);
                                membership.setUpdatedAt(Instant.now());
                                membershipRepository.save(membership);
                            });

                    return userRepository.save(user);
                })
                .orElseThrow(() -> new RuntimeException("User not found with id " + id));

    }

    /**
     * Mirrors a role change onto the membership, which is what actually grants
     * access.
     *
     * <p>{@code User.role} is the column the user list renders from;
     * {@code Membership.roles} is the one authorisation reads. Keeping both is
     * how a person's displayed role and their real permissions stay the same
     * thing.
     *
     * <p>Does nothing for a user with no membership in this business — rows
     * predating sign-in provisioning, and the {@code null} user id that
     * {@code Membership} still permits. Those users cannot sign in, so there is
     * no access to keep in step.
     */
    private void syncMembershipRoles(String userId, Set<Role> roles) {
        membershipRepository
                .findForUserAndTenant(userId, TenantContext.requireTenantId())
                .ifPresent(membership -> {
                    membership.setRoles(new HashSet<>(roles));
                    membership.setUpdatedAt(Instant.now());
                    membershipRepository.save(membership);
                });
    }

    /**
     * Mirrors an email or password change onto the sign-in identity.
     *
     * <p>{@code /auth/login} reads {@code account.email} and
     * {@code account.password_hash}; {@code User.email} and {@code User.password}
     * are legacy columns that nothing authenticates against. Changing only the
     * user row therefore looks like it worked and changes nothing about how the
     * person signs in — the failure only shows up later, at the login screen.
     *
     * <p>Does nothing for a user with no membership. Those exist: rows created
     * before sign-in provisioning was added, and the {@code null} user id that
     * {@code Membership} still permits.
     */
    private void syncAccount(String userId, String newEmail, String newRawPassword) {
        if (newEmail == null && newRawPassword == null) {
            return;
        }
        Optional<Membership> membership = membershipRepository
                .findForUserAndTenant(userId, TenantContext.requireTenantId());
        if (membership.isEmpty()) {
            return;
        }
        Account account = membership.get().getAccount();

        if (newEmail != null) {
            String normalised = newEmail.trim().toLowerCase(Locale.ROOT);
            if (!normalised.equals(account.getEmail())) {
                // Platform-wide, unlike the check the caller already did against
                // this business's own users.
                if (accountRepository.existsByEmailIgnoreCase(normalised)) {
                    throw new BusinessValidationException("Email already exists: " + newEmail);
                }
                account.setEmail(normalised);
            }
        }
        if (newRawPassword != null) {
            account.setPasswordHash(passwordEncoder.encode(newRawPassword));
        }
        account.setUpdatedAt(Instant.now());
        accountRepository.save(account);
    }

    /**
     * Sets a staff member's password on their behalf.
     *
     * <p>The only way back in for someone who has forgotten theirs. There is no
     * self-service reset — that needs an email channel this deployment does not
     * have — so without this the shop's answer to a forgotten password was a
     * database query. The code to write a new hash already existed in
     * {@link #syncAccount}, but {@code UserUpdateDto.password} is {@code @Null},
     * so no request could ever reach it.
     *
     * <p>No current password is asked for, since the point is that it is
     * unknown; the authority is {@code UPDATE_USER} instead. That does mean
     * anyone who can administer users can take over any account in the business,
     * including the owner's. It is inherent to the feature rather than an
     * oversight — a reset an administrator cannot perform is not a reset — and
     * {@code UPDATE_USER} is already enough to rename someone's sign-in email,
     * so the permission is not the place to draw a finer line.
     *
     * <p>Written to {@code account.password_hash}, which is what
     * {@code /auth/login} checks. {@code User.password} is kept in step only so
     * the two never disagree; nothing authenticates against it.
     */
    public void resetPassword(String targetUserId, ResetPasswordDto dto) {

        String actorId = UserContext.getUserId();
        if (!roleAuthorization.hasUpdateUserPermission(actorId)) {
            throw new SecurityException("User does not have permission to reset passwords");
        }

        User target = userRepository.findById(targetUserId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id " + targetUserId));

        // A deleted person's membership is REVOKED, so they cannot sign in
        // whatever their password is. Handing back "password reset" for someone
        // who still cannot get in would be a lie the owner only discovers when
        // the new password is refused too.
        if (target.isDeleted()) {
            throw new BusinessValidationException(
                    "This user has been deleted. Restore them before resetting their password.");
        }

        Account account = membershipRepository
                .findForUserAndTenant(targetUserId, TenantContext.requireTenantId())
                .map(Membership::getAccount)
                .orElseThrow(() -> new BusinessValidationException(
                        "This user has no sign-in account, so there is no password to reset."));

        String encodedPassword = passwordEncoder.encode(dto.getNewPassword());
        account.setPasswordHash(encodedPassword);
        account.setUpdatedAt(Instant.now());
        accountRepository.save(account);

        target.setPassword(encodedPassword);
        target.setUpdated_by_id(actorId);
        userRepository.findById(actorId).ifPresent(actor ->
                target.setUpdated_by_name((actor.getFirstName() + " " + actor.getLastName()).trim()));
        target.setUpdated_date(LocalDate.now());
        target.setUpdated_time(LocalTime.now());
        userRepository.save(target);
    }

    /**
     * Change password for the logged-in user.
     *
     * <p>Checked and written against {@code account}, not {@code User.password}.
     * That column is not what sign-in reads, so the previous version verified
     * the old password against a value the user had never typed and wrote the
     * new one somewhere login would never look: the change appeared to succeed
     * and the old password kept working. For a business owner it could not even
     * get that far — registration stores an empty string there, so every attempt
     * failed on "Current password is incorrect".
     */
    public void changePassword(String userId, ChangePasswordDto dto) {

        User user = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        Account account = membershipRepository
                .findForUserAndTenant(userId, TenantContext.requireTenantId())
                .map(Membership::getAccount)
                .orElseThrow(() -> new BusinessValidationException(
                        "This user has no sign-in account, so there is no password to change."));

        if (!passwordEncoder.matches(dto.getCurrentPassword(), account.getPasswordHash())) {
            throw new RuntimeException("Current password is incorrect");
        }

        if (!dto.getNewPassword().equals(dto.getConfirmPassword())) {
            throw new RuntimeException("New password and confirm password do not match");
        }

        if (passwordEncoder.matches(dto.getNewPassword(), account.getPasswordHash())) {
            throw new RuntimeException("New password cannot be the same as current password");
        }

        if (dto.getNewPassword().length() < 6) {
            throw new RuntimeException("Password must be at least 6 characters long");
        }

        // Encode and set new password
        String encodedPassword = passwordEncoder.encode(dto.getNewPassword());
        account.setPasswordHash(encodedPassword);
        account.setUpdatedAt(Instant.now());
        accountRepository.save(account);

        // Kept in step so the two never disagree, though nothing reads it.
        user.setPassword(encodedPassword);

        // Update metadata
        user.setUpdated_date(LocalDate.now());
        user.setUpdated_time(LocalTime.now());
        user.setUpdated_by_id(userId);

        userRepository.save(user);
    }
}