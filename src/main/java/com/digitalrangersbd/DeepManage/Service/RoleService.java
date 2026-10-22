package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.RoleDto;
import com.digitalrangersbd.DeepManage.Dto.RoleUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Membership;
import com.digitalrangersbd.DeepManage.Entity.Role;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.MembershipRepository;
import com.digitalrangersbd.DeepManage.Repository.RoleRepository;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;

@Service
@Transactional
public class RoleService {

    private final RoleRepository roleRepository;
    private final RoleAuthorization roleAuthorization;
    private final UserRepository userRepository;
    private final MembershipRepository membershipRepository;

    public RoleService(RoleRepository roleRepository, RoleAuthorization roleAuthorization, UserRepository userRepository, MembershipRepository membershipRepository) {

        this.roleRepository = roleRepository;
        this.roleAuthorization = roleAuthorization;
        this.userRepository = userRepository;
        this.membershipRepository = membershipRepository;
    }

    //Create new role
    public Role createRole(RoleDto dto) {

        String userId = UserContext.getUserId();

        if(!roleAuthorization.hasCreateRolePermission(userId)){
            throw new SecurityException("User does not have the permission to create role.");
        }

        Role role = new Role();
        role.setName(dto.getName());
        role.setPermission(dto.getPermission());
        role.setCreated_by_id(userId);
        User currentUser = userRepository.findById(userId)
                .orElseThrow(() -> new RuntimeException("User not found"));
        role.setCreated_by_name(currentUser.getFirstName()+" "+currentUser.getLastName());


        // Set timestamps
        role.setCreated_date(LocalDate.now());
        role.setCreated_time(LocalTime.now());
        role.setUpdated_date(LocalDate.now());
        role.setUpdated_time(LocalTime.now());

        return roleRepository.save(role);

    }

    //Get roles
    public List<Role> getAllRoles() {

        String userId = UserContext.getUserId();
//        if(!roleAuthorization.hasViewRolePermission(userId)){
//            throw new SecurityException("User does not have the permission to view role.");
//        }

        return roleRepository.findByDeletedFalseOrderByIdDesc();
    }

    //Get roles by id
    public Optional<Role> getRolesById(String id) {

        String userId = UserContext.getUserId();
//        if(!roleAuthorization.hasViewRolePermission(userId)){
//            throw new SecurityException("User does not have the permission to view role.");
//        }

        return roleRepository.findById(id);
    }

    //update role
    public Role updateRole(String id, RoleUpdateDto dto) {

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateRolePermission(userId)){
            throw new SecurityException("User does not have the permission to update role.");
        }

        return roleRepository.findById(id)
                .map(existingRole -> {
                    if (existingRole.isSystemRole()) {
                        throw new BusinessValidationException(
                                "'" + existingRole.getName() + "' is a system role and cannot be modified.");
                    }
                    if (dto.getName() != null) existingRole.setName(dto.getName());
                    if (dto.getPermission() != null) {
                        existingRole.getPermission().clear();
                        existingRole.setPermission(dto.getPermission());
                    }

                    existingRole.setUpdated_by_id(userId);
                    User currentUser = userRepository.findById(userId)
                            .orElseThrow(() -> new RuntimeException("User not found"));
                    existingRole.setUpdated_by_name(currentUser.getFirstName()+" "+currentUser.getLastName());
                    existingRole.setUpdated_date(LocalDate.now());
                    existingRole.setUpdated_time(LocalTime.now());

                    return roleRepository.save(existingRole);
                })
                .orElseThrow(() -> new RuntimeException("Role not found with id " + id));
    }

    //delete role
    public Role deleteRole(String id) {
        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasDeleteRolePermission(userId)) {
            throw new SecurityException("No permission to delete role.");
        }

        // System roles (Owner, Customer, Supplier) are provisioned during
        // registration and must always exist. Refuse deletion outright.
        roleRepository.findById(id).ifPresent(role -> {
            if (role.isSystemRole()) {
                throw new BusinessValidationException(
                        "'" + role.getName() + "' is a system role and cannot be deleted.");
            }
        });

        // Deleting is a soft delete: the row survives, and so does every
        // membership_role link pointing at it. Authorisation resolves
        // permissions through those links and never looks at the deleted flag,
        // so a "deleted" role kept granting everything it always had — to people
        // an owner could no longer see holding it, because the role had
        // disappeared from the role list. Refusing while anyone still holds it
        // forces the reassignment that makes the deletion mean something, and
        // incidentally stops an owner deleting the Owner role out from under
        // themselves.
        refuseIfStillAssigned(id);

        return roleRepository.findById(id)
                .map(role -> {
                    User currentUser = userRepository.findById(userId)
                            .orElseThrow(() -> new RuntimeException("User not found"));

                    role.setDeleted(true);
                    role.setDeletedById(userId);
                    role.setDeletedByName(currentUser.getFirstName() + " " + currentUser.getLastName());
                    role.setDeletedDate(LocalDate.now());
                    role.setDeletedTime(LocalTime.now());

                    return roleRepository.save(role);
                })
                .orElseThrow(() -> new RuntimeException("Role not found with id " + id));
    }

    /**
     * Refuses deletion while the role is someone's live source of permissions,
     * naming who so the owner can act on it rather than guess.
     */
    private void refuseIfStillAssigned(String roleId) {
        List<Membership> holders = membershipRepository
                .findActiveHoldersOfRole(roleId, TenantContext.requireTenantId());
        if (holders.isEmpty()) {
            return;
        }

        String names = holders.stream()
                .map(Membership::getUserId)
                .filter(Objects::nonNull)
                .map(userRepository::findById)
                .flatMap(Optional::stream)
                .map(u -> (u.getFirstName() + " " + (u.getLastName() == null ? "" : u.getLastName())).trim())
                .sorted()
                .limit(5)
                .collect(Collectors.joining(", "));

        throw new BusinessValidationException(
                "This role is still assigned to " + holders.size()
                        + (holders.size() == 1 ? " user" : " users")
                        + (names.isBlank() ? "" : " (" + names + ")")
                        + ". Move them to another role before deleting it.");
    }

}