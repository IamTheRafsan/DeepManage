package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.ExpenseCategoryDto;
import com.digitalrangersbd.DeepManage.Dto.ExpenseCategoryUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.ExpenseCategory;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.ExpenseCategoryRepository;
import com.digitalrangersbd.DeepManage.Repository.ExpenseRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class ExpenseCategoryService {

    private final ExpenseCategoryRepository expenseCategoryRepository;
    private final ExpenseRepository expenseRepository;
    private final RoleAuthorization roleAuthorization;

    public ExpenseCategoryService(ExpenseCategoryRepository expenseCategoryRepository, ExpenseRepository expenseRepository, RoleAuthorization roleAuthorization) {
        this.expenseCategoryRepository = expenseCategoryRepository;
        this.expenseRepository = expenseRepository;
        this.roleAuthorization = roleAuthorization;
    }

    //Create Expense Category
    public ExpenseCategory createExpenseCategory(ExpenseCategoryDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasCreateExpenseCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to create expense category");
        }

        if (expenseCategoryRepository.existsByNameAndDeletedFalse(dto.getName())) {
            throw new DuplicateResourceException("An expense category with the name '" + dto.getName() + "' already exists.");
        }
        if (expenseCategoryRepository.existsByNameAndDeletedTrue(dto.getName())) {
            throw new BusinessValidationException("An expense category with the name '" + dto.getName() + "' already exists in trash. Please restore it from trash instead.");
        }

        ExpenseCategory expenseCategory = new ExpenseCategory();
        expenseCategory.setName(dto.getName());
        expenseCategory.setCreated_date(LocalDate.now());
        expenseCategory.setCreated_time(LocalTime.now());
        expenseCategory.setUpdated_date(LocalDate.now());
        expenseCategory.setUpdated_time(LocalTime.now());
        expenseCategory.setCreated_by_id(userId);

        return expenseCategoryRepository.save(expenseCategory);
    }

    //View expense category
    public List<ExpenseCategory> getExpenseCategory(){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewExpenseCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to view expense category");
        }
        else{
            return expenseCategoryRepository.findAll()
                    .stream()
                    .filter(outlet -> !outlet.isDeleted())
                    .toList();
        }
    }

    //View expense category by id
    public Optional<ExpenseCategory> getExpenseCategoryById(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewExpenseCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to view expense category");
        }
        else{
            if(!expenseCategoryRepository.existsById(id)){
                throw new RuntimeException("Expense Category does not exists");
            }
            else{
                return expenseCategoryRepository.findById(id);
            }
        }
    }

    //Update Expense Category
    public ExpenseCategory updateExpenseCategory(Long id, ExpenseCategoryUpdateDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateExpenseCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to update expense category");
        }

        if (dto.getName() != null) {
            if (expenseCategoryRepository.existsByNameAndDeletedFalseAndIdNot(dto.getName(), id)) {
                throw new DuplicateResourceException("An expense category with the name '" + dto.getName() + "' already exists.");
            }
            if (expenseCategoryRepository.existsByNameAndDeletedTrueAndIdNot(dto.getName(), id)) {
                throw new BusinessValidationException("An expense category with the name '" + dto.getName() + "' already exists in trash. Please restore it from trash instead.");
            }
        }

        return expenseCategoryRepository.findById(id)
                .map(expenseCategory -> {
                    if(dto.getName() != null) expenseCategory.setName(dto.getName());
                    expenseCategory.setUpdated_date(LocalDate.now());
                    expenseCategory.setUpdated_time(LocalTime.now());
                    expenseCategory.setUpdated_by_id(userId);

                    return expenseCategoryRepository.save(expenseCategory);
                })
                .orElseThrow(() -> new RuntimeException("Expense category does not exists."));
    }

    //Delete Expense Category
    public ExpenseCategory deleteExpenseCategory(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasDeleteExpenseCategoryPermission(userId)){
            throw new SecurityException("User does not have the permission to delete expense category");
        }

        if (expenseRepository.existsByCategoryIdAndDeletedFalse(id)) {
            throw new BusinessValidationException("Cannot delete expense category because active expenses are assigned to it. Please reassign or delete those expenses first.");
        }

        return expenseCategoryRepository.findById(id)
                .map(expenseCategory -> {
                    expenseCategory.setDeleted(true);
                    expenseCategory.setDeletedById(userId);
                    expenseCategory.setDeletedDate(LocalDate.now());
                    expenseCategory.setDeletedTime(LocalTime.now());

                    return expenseCategoryRepository.save(expenseCategory);
                })
                .orElseThrow(() -> new RuntimeException("Expense category not found with id " + id));
    }

}
