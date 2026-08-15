package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.BrandDto;
import com.digitalrangersbd.DeepManage.Dto.BrandUpdateDto;
import com.digitalrangersbd.DeepManage.Dto.ExpenseCategoryDto;
import com.digitalrangersbd.DeepManage.Dto.ExpenseCategoryUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Brand;
import com.digitalrangersbd.DeepManage.Entity.ExpenseCategory;
import com.digitalrangersbd.DeepManage.Service.ExpenseCategoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/expense-category")
public class ExpenseCategoryController {
    public final ExpenseCategoryService expenseCategoryService;

    public ExpenseCategoryController(ExpenseCategoryService expenseCategoryService) {
        this.expenseCategoryService = expenseCategoryService;
    }

    //Create new expense category
    @PostMapping("/add")
    public ResponseEntity<?> createExpenseCategory(@Valid @RequestBody ExpenseCategoryDto dto){

        try{
            ExpenseCategory expenseCategory = expenseCategoryService.createExpenseCategory(dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(expenseCategory);
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }catch (com.digitalrangersbd.DeepManage.Exception.BusinessValidationException | com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new com.digitalrangersbd.DeepManage.GlobalExceptionHandler.ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), e.getMessage(), java.time.LocalDateTime.now().toString()));
        } catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }


    //View all expense category
    @GetMapping("/view")
    public ResponseEntity<List<ExpenseCategory>> getExpenseCategory(){

        try{
            return ResponseEntity.ok(expenseCategoryService.getExpenseCategory());
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.ok(Collections.emptyList());
        }
    }

    //View Expense category by id
    @GetMapping("/view/{id}")
    public ResponseEntity<ExpenseCategory> getExpenseCategoryById(@PathVariable Long id){

        try{
            return ResponseEntity.of(expenseCategoryService.getExpenseCategoryById(id));
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Update expense category
    @PutMapping("/update/{id}")
    public ResponseEntity<?> updateExpenseCategory(@PathVariable Long id, @Valid @RequestBody ExpenseCategoryUpdateDto dto){

        try{
            ExpenseCategory expenseCategory = expenseCategoryService.updateExpenseCategory(id, dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(expenseCategory);
        } catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (com.digitalrangersbd.DeepManage.Exception.BusinessValidationException | com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new com.digitalrangersbd.DeepManage.GlobalExceptionHandler.ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), e.getMessage(), java.time.LocalDateTime.now().toString()));
        } catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Delete Expense Category
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<?> deleteExpenseCategory(@PathVariable Long id){
        try{
            ExpenseCategory deletedExpenseCategory = expenseCategoryService.deleteExpenseCategory(id);

            if(deletedExpenseCategory != null){
                return ResponseEntity.noContent().build();
            }
            else {
                return ResponseEntity.notFound().build();
            }
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }catch (com.digitalrangersbd.DeepManage.Exception.BusinessValidationException e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(new com.digitalrangersbd.DeepManage.GlobalExceptionHandler.ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), e.getMessage(), java.time.LocalDateTime.now().toString()));
        }
    }
}
