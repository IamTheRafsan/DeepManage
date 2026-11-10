package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.CategoryDto;
import com.digitalrangersbd.DeepManage.Dto.CategoryUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Category;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.GlobalExceptionHandler.ErrorResponse;
import com.digitalrangersbd.DeepManage.Service.CategoryService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/category")
public class CategoryController {

    private final CategoryService categoryService;

    public CategoryController(CategoryService categoryService) {
        this.categoryService = categoryService;
    }

    //Create new category
    @PostMapping("/add")
    public ResponseEntity<?> createCategory(@Valid @RequestBody CategoryDto dto){

        try{
            Category createdCategory = categoryService.createCategory(dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(createdCategory);
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }catch (DuplicateResourceException | BusinessValidationException e){
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponse(HttpStatus.CONFLICT.value(), HttpStatus.CONFLICT.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }


    //View all category
    @GetMapping("/view")
    public ResponseEntity<List<Category>> getCategory(){

        try{
            return ResponseEntity.ok(categoryService.getCategory());
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.ok(Collections.emptyList());
        }
    }

    //View category by id
    @GetMapping("/view/{id}")
    public ResponseEntity<Category> getCategoryById(@PathVariable Long id){

        try{
            return ResponseEntity.of(categoryService.getCategoryById(id));
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Update category
    @PutMapping("/update/{id}")
    public ResponseEntity<?> updateCategory(@PathVariable Long id, @Valid @RequestBody CategoryUpdateDto dto){

        try{
            Category category = categoryService.updateCategory(id, dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(category);
        } catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (DuplicateResourceException | BusinessValidationException e){
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponse(HttpStatus.CONFLICT.value(), HttpStatus.CONFLICT.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }

    //Delete Category
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<?> deleteCategory(@PathVariable Long id){

        try{
            Category deletedCategory = categoryService.deleteCategory(id);

            if(deletedCategory != null){
                return ResponseEntity.noContent().build();
            }
            else {
                return ResponseEntity.notFound().build();
            }
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }catch (BusinessValidationException e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }

    //Restore Category
    @PutMapping("/restore/{id}")
    public ResponseEntity<?> restoreCategory(@PathVariable Long id){
        try{
            Category restoredCategory = categoryService.restoreCategory(id);
            return ResponseEntity.ok(restoredCategory);
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }
}