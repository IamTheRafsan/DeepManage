package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.CategoryDto;
import com.digitalrangersbd.DeepManage.Dto.CategoryUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Category;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.CategoryRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class CategoryService {

    private final CategoryRepository categoryRepository;
    private final RoleAuthorization roleAuthorization;
    private final ProductRepository productRepository;

    public CategoryService(CategoryRepository categoryRepository, RoleAuthorization roleAuthorization, ProductRepository productRepository) {
        this.categoryRepository = categoryRepository;
        this.roleAuthorization = roleAuthorization;
        this.productRepository = productRepository;
    }

    //Add new category
    public Category createCategory(CategoryDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasCreateCategoryPermission(userId)){
            throw new SecurityException("User does not have permission to create Category");
        }
        else{

            if(categoryRepository.existsByCode(dto.getCode())){
                throw new DuplicateResourceException("Category code '" + dto.getCode() + "' already exists. Please use a different code.");
            } else if (categoryRepository.existsByName(dto.getName())) {
                throw new DuplicateResourceException("Category name '" + dto.getName() + "' already exists. Please use a different name.");
            }
            else {
                Category category = new Category();
                category.setName(dto.getName());
                category.setCode(dto.getCode());

                category.setCreated_date(LocalDate.now());
                category.setCreated_time(LocalTime.now());
                category.setUpdated_date(LocalDate.now());
                category.setUpdated_time(LocalTime.now());
                category.setCreated_by_id(userId);

                return categoryRepository.save(category);
            }

        }
    }

    //Get category
    public List<Category> getCategory(){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewCategoryPermission(userId)){
            throw new SecurityException("User does not have permission to view category");
        }
        else {
            return categoryRepository.findByDeletedFalseOrderByIdDesc();
        }
    }

    //Get category by id
    public Optional<Category> getCategoryById(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewCategoryPermission(userId)){
            throw new SecurityException("User does not have permission to view category");
        }
        else {
            return categoryRepository.findById(id);
        }
    }


    //Update Category
    public Category updateCategory(Long id, CategoryUpdateDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateCategoryPermission(userId)){
            throw new SecurityException("User does not have permission to update category");
        }
        else{
            return categoryRepository.findById(id)
                    .map(category -> {
                        if(dto.getCode() != null){
                            // Only check if code is actually different from current
                            if(!dto.getCode().equals(category.getCode()) && categoryRepository.existsByCode(dto.getCode())){
                                throw new DuplicateResourceException("Category code '" + dto.getCode() + "' already exists. Please use a different code.");
                            }
                            else category.setCode(dto.getCode());
                        }
                        if(dto.getName() != null){
                            // Only check if name is actually different from current
                            if(!dto.getName().equals(category.getName()) && categoryRepository.existsByName(dto.getName())){
                                throw new DuplicateResourceException("Category name '" + dto.getName() + "' already exists. Please use a different name.");
                            }
                            else category.setName(dto.getName());
                        }

                        category.setUpdated_time(LocalTime.now());
                        category.setUpdated_date(LocalDate.now());
                        category.setUpdated_by_id(userId);

                        return categoryRepository.save(category);
                    })
                    .orElseThrow(() -> new RuntimeException("Category not found with id " + id));
        }
    }

    //Delete Category
    public Category deleteCategory(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasDeleteCategoryPermission(userId)){
            throw new SecurityException("User does not have permission to delete category");
        }

        // Guard: prevent deletion if category is assigned to active products
        boolean hasActiveProducts = !productRepository.findByDeletedFalseAndCategoryId(id).isEmpty();
        if (hasActiveProducts) {
            throw new BusinessValidationException("Cannot delete category because active products are assigned to it. Please reassign or delete those products first.");
        }

        return categoryRepository.findById(id)
                .map(category -> {
                    category.setDeleted(true);
                    category.setDeletedById(userId);
                    category.setDeletedDate(LocalDate.now());
                    category.setDeletedTime(LocalTime.now());

                    return categoryRepository.save(category);
                })
                .orElseThrow(() -> new RuntimeException("Category not found with id " + id));
    }

    //Restore Category
    public Category restoreCategory(Long id){
        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateCategoryPermission(userId)){
            throw new SecurityException("User does not have permission to restore category");
        }
        return categoryRepository.findById(id)
                .map(category -> {
                    category.setDeleted(false);
                    category.setDeletedById(null);
                    category.setDeletedDate(null);
                    category.setDeletedTime(null);
                    category.setUpdated_by_id(userId);
                    category.setUpdated_date(LocalDate.now());
                    category.setUpdated_time(LocalTime.now());
                    return categoryRepository.save(category);
                })
                .orElseThrow(() -> new RuntimeException("Category not found with id " + id));
    }
}
