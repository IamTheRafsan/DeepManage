package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.ExpenseDto;
import com.digitalrangersbd.DeepManage.Dto.ExpenseUpdateDto;
import com.digitalrangersbd.DeepManage.Dto.OutletDto;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class ExpenseService {

    private final ExpenseRepository expenseRepository;
    private final RoleAuthorization roleAuthorization;
    private final ExpenseCategoryRepository expenseCategoryRepository;
    private final PaymentTypeRepository paymentTypeRepository;
    private final WarehouseRepository warehouseRepository;
    private final OutletRepository outletRepository;
    private final UserRepository userRepository;

    public ExpenseService(ExpenseRepository expenseRepository, RoleAuthorization roleAuthorization, ExpenseCategoryRepository expenseCategoryRepository, PaymentTypeRepository paymentTypeRepository, WarehouseRepository warehouseRepository, OutletRepository outletRepository, UserRepository userRepository) {
        this.expenseRepository = expenseRepository;
        this.roleAuthorization = roleAuthorization;
        this.expenseCategoryRepository = expenseCategoryRepository;
        this.paymentTypeRepository = paymentTypeRepository;
        this.warehouseRepository = warehouseRepository;
        this.outletRepository = outletRepository;
        this.userRepository = userRepository;
    }

    //Create new expense
    public Expense createExpense(ExpenseDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasCreateExpensePermission(userId)){
            throw new SecurityException("User does not have the persmission to create expense.");
        }
        else{
            Expense expense = new Expense();
            expense.setName(dto.getName());
            expense.setStatus(dto.getStatus());
            expense.setAmount(dto.getAmount());
            expense.setDescription(dto.getDescription());

            expense.setCreated_date(LocalDate.now());
            expense.setCreated_time(LocalTime.now());
            expense.setUpdated_date(LocalDate.now());
            expense.setUpdated_time(LocalTime.now());
            expense.setCreated_by_id(userId);

            if(dto.getCategory() != null){
                ExpenseCategory expenseCategory = expenseCategoryRepository.findById(dto.getCategory().getId())
                        .orElseThrow(() -> new RuntimeException("Expense category does not exists"));
                expense.setCategory(expenseCategory);
            }

            if(dto.getPaymentType() != null){
                PaymentType paymentType = paymentTypeRepository.findById(dto.getPaymentType())
                        .orElseThrow(() -> new RuntimeException("Payment type does not exists"));
                expense.setPaymentType(paymentType);
            }

            if(dto.getWarehouseId() != null){
                Warehouse warehouse = warehouseRepository.findById(dto.getWarehouseId())
                        .orElseThrow(() -> new RuntimeException("Warehouse does not exists"));
                expense.setWarehouse(warehouse);
            }

            if(dto.getOutletId() != null){
                Outlet outlet = outletRepository.findById(dto.getOutletId())
                        .orElseThrow(() -> new RuntimeException("Outlet does not exists"));
                expense.setOutlet(outlet);
            }

            if(dto.getUserId() != null){
                User user =  userRepository.findById(dto.getUserId())
                        .orElseThrow(() -> new RuntimeException("User does not exist"));
                expense.setUserId(user);
            }

            return expenseRepository.save(expense);

        }

    }

    //View all expense
    public List<Expense> getAllExpense(){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewExpensePermission(userId)){
            throw new SecurityException("User does not have the persmission to view expense.");
        }
        else{
            return expenseRepository.findAll()
                    .stream()
                    .filter(outlet -> !outlet.isDeleted())
                    .toList();
        }
    }

    //View expense by id
    public Optional<Expense> getExpenseById(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewExpensePermission(userId)){
            throw new SecurityException("User does not have the persmission to view expense.");
        }
        else{
            return expenseRepository.findById(id);
        }
    }

    //Update expense
    public Expense updateExpense(Long id, ExpenseUpdateDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateExpensePermission(userId)){
            throw new SecurityException("User does not have the persmission to update expense.");
        }
        else{
            return expenseRepository.findById(id)
                    .map(expense -> {
                        if(dto.getName() != null) expense.setName(dto.getName());
                        if(dto.getStatus() != null) expense.setStatus(dto.getStatus());
                        if(dto.getAmount() != null) expense.setAmount(dto.getAmount());
                        if(dto.getDescription() != null) expense.setDescription(dto.getDescription());

                        expense.setUpdated_date(LocalDate.now());
                        expense.setUpdated_time(LocalTime.now());
                        expense.setUpdated_by_id(userId);

                        if(dto.getCategory() != null){
                            ExpenseCategory expenseCategory = expenseCategoryRepository.findById(dto.getCategory().getId())
                                    .orElseThrow(() -> new RuntimeException("Expense category does not exists"));
                            expense.setCategory(expenseCategory);
                        }

                        if(dto.getPaymentType() != null){
                            PaymentType paymentType = paymentTypeRepository.findById(dto.getPaymentType().getId())
                                    .orElseThrow(() -> new RuntimeException("Payment type does not exists"));
                            expense.setPaymentType(paymentType);
                        }

                        if(dto.getWarehouseId() != null){
                            Warehouse warehouse = warehouseRepository.findById(dto.getWarehouseId())
                                    .orElseThrow(() -> new RuntimeException("Warehouse does not exists"));
                            expense.setWarehouse(warehouse);
                        }

                        if(dto.getOutletId() != null){
                            Outlet outlet = outletRepository.findById(dto.getOutletId())
                                    .orElseThrow(() -> new RuntimeException("Outlet does not exists"));
                            expense.setOutlet(outlet);
                        }

                        if(dto.getUserId() != null){
                            User user =  userRepository.findById(dto.getUserId())
                                    .orElseThrow(() -> new RuntimeException("User does not exist"));
                            expense.setUserId(user);
                        }

                        return expenseRepository.save(expense);

                    })
                    .orElseThrow(() -> new RuntimeException("Expense does not exists."));
        }
    }

    //Delete expense
    public Expense deleteExpense(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasDeleteExpensePermission(userId)){
            throw new SecurityException("User does not have the persmission to delete expense.");
        }
        return expenseRepository.findById(id)
                .map(expense -> {
                    expense.setDeleted(true);
                    expense.setDeletedById(userId);
                    expense.setDeletedDate(LocalDate.now());
                    expense.setDeletedTime(LocalTime.now());

                    return expenseRepository.save(expense);
                })
                .orElseThrow(() -> new RuntimeException("User not found with id " + id));

    }
}

