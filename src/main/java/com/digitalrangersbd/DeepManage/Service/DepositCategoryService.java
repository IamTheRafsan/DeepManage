package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.DepositCategoryDto;
import com.digitalrangersbd.DeepManage.Dto.DepositCategoryUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.DepositCategory;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.DepositCategoryRepository;
import com.digitalrangersbd.DeepManage.Repository.DepositRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class DepositCategoryService {

    private final DepositCategoryRepository depositCategoryRepository;
    private final DepositRepository depositRepository;
    private final RoleAuthorization roleAuthorization;

    public DepositCategoryService(DepositCategoryRepository depositCategoryRepository, DepositRepository depositRepository, RoleAuthorization roleAuthorization) {
        this.depositCategoryRepository = depositCategoryRepository;
        this.depositRepository = depositRepository;
        this.roleAuthorization = roleAuthorization;
    }


    //Create Deposit Category
    public DepositCategory createDepositCategory(DepositCategoryDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasCreateDepositCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to create deposit category");
        }

        if (depositCategoryRepository.existsByNameAndDeletedFalse(dto.getName())) {
            throw new DuplicateResourceException("A deposit category with the name '" + dto.getName() + "' already exists.");
        }
        if (depositCategoryRepository.existsByNameAndDeletedTrue(dto.getName())) {
            throw new BusinessValidationException("A deposit category with the name '" + dto.getName() + "' already exists in trash. Please restore it from trash instead.");
        }

        DepositCategory depositCategory = new DepositCategory();
        depositCategory.setName(dto.getName());
        depositCategory.setCreated_date(LocalDate.now());
        depositCategory.setCreated_time(LocalTime.now());
        depositCategory.setUpdated_date(LocalDate.now());
        depositCategory.setUpdated_time(LocalTime.now());
        depositCategory.setCreated_by_id(userId);

        return depositCategoryRepository.save(depositCategory);
    }

    //View deposit category
    public List<DepositCategory> getDepositCategory(){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewDepositCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to view deposit category");
        }
        else{
            return depositCategoryRepository.findAll()
                    .stream()
                    .filter(outlet -> !outlet.isDeleted())
                    .toList();
        }
    }

    //View deposit category by id
    public Optional<DepositCategory> getDepositCategoryById(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewDepositCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to view deposit category");
        }
        else{
            if(!depositCategoryRepository.existsById(id)){
                throw new RuntimeException("Deposit Category does not exists");
            }
            else{
                return depositCategoryRepository.findById(id);
            }
        }
    }

    //Update Deposit Category
    public DepositCategory updateDepositCategory(Long id, DepositCategoryUpdateDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateDepositCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to update deposit category");
        }

        if (dto.getName() != null) {
            if (depositCategoryRepository.existsByNameAndDeletedFalseAndIdNot(dto.getName(), id)) {
                throw new DuplicateResourceException("A deposit category with the name '" + dto.getName() + "' already exists.");
            }
            if (depositCategoryRepository.existsByNameAndDeletedTrueAndIdNot(dto.getName(), id)) {
                throw new BusinessValidationException("A deposit category with the name '" + dto.getName() + "' already exists in trash. Please restore it from trash instead.");
            }
        }

        return depositCategoryRepository.findById(id)
                .map(depositCategory -> {
                    if(dto.getName() != null) depositCategory.setName(dto.getName());
                    depositCategory.setUpdated_date(LocalDate.now());
                    depositCategory.setUpdated_time(LocalTime.now());
                    depositCategory.setUpdated_by_id(userId);

                    return depositCategoryRepository.save(depositCategory);
                })
                .orElseThrow(() -> new RuntimeException("Deposit category does not exists."));
    }

    //Delete Deposit Category
    public DepositCategory deleteDepositCategory(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasDeleteDepositCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to delete deposit category");
        }

        if (depositRepository.existsByCategoryIdAndDeletedFalse(id)) {
            throw new BusinessValidationException("Cannot delete deposit category because active deposits are assigned to it. Please reassign or delete those deposits first.");
        }

        return depositCategoryRepository.findById(id)
                .map(depositCategory -> {
                    depositCategory.setDeleted(true);
                    depositCategory.setDeletedById(userId);
                    depositCategory.setDeletedDate(LocalDate.now());
                    depositCategory.setDeletedTime(LocalTime.now());

                    return depositCategoryRepository.save(depositCategory);
                })
                .orElseThrow(() -> new RuntimeException("Deposit category not found with id " + id));

    }
}
