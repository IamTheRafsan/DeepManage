package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.ProductDto;
import com.digitalrangersbd.DeepManage.Dto.ProductUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Brand;
import com.digitalrangersbd.DeepManage.Entity.Category;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.BrandRepository;
import com.digitalrangersbd.DeepManage.Repository.CategoryRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Optional;

@Service
@Transactional
public class ProductService {

    private final ProductRepository productRepository;
    private final RoleAuthorization roleAuthorization;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;

    public ProductService(ProductRepository productRepository, RoleAuthorization roleAuthorization, BrandRepository brandRepository, CategoryRepository categoryRepository) {
        this.productRepository = productRepository;
        this.roleAuthorization = roleAuthorization;
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
    }

    //Create new product
    public Product createProduct(ProductDto dto){

        String userId = UserContext.getUserId();

        if(!roleAuthorization.hasCreateProductPermission(userId)){
            throw new SecurityException("User do not have the permission to create product");
        }
        if (productRepository.existsByCode(dto.getCode())) {
            throw new RuntimeException("The Product code already exits:"+ dto.getCode());
        }
        if (dto.getBrandId() != null && !brandRepository.existsById(dto.getBrandId())) {
            throw new RuntimeException("Brand does not exist");
        }
        if (!categoryRepository.existsById(dto.getCategoryId())) {
            throw new RuntimeException("Category does not exits");
        }
        else{
            Product product = new Product();
            product.setName(dto.getName());
            product.setCode(dto.getCode());
            product.setDescription(dto.getDescription());
            product.setStatus(dto.getStatus());

            // Convert to BigDecimal if needed
            if (dto.getPrice() != null) {
                product.setPrice(BigDecimal.valueOf(dto.getPrice()));
            }

            // Opening stock and minimum stock level (new fields)
            if (dto.getOpeningStock() != null) {
                product.setOpeningStock(BigDecimal.valueOf(dto.getOpeningStock()));
            } else {
                product.setOpeningStock(BigDecimal.ZERO);
            }

            if (dto.getMinimumStockLevel() != null) {
                product.setMinimumStockLevel(BigDecimal.valueOf(dto.getMinimumStockLevel()));
            } else {
                product.setMinimumStockLevel(new BigDecimal("10"));
            }

            // Note: stock field is being deprecated - use openingStock + transactions instead
            // Keep for backward compatibility
            if (dto.getStock() != null) {
                product.setStock(dto.getStock());
            }

            product.setCreated_by_id(userId);

            if(dto.getBrandId() != null){
                Brand brand = brandRepository.findById(dto.getBrandId())
                        .orElseThrow(() -> new RuntimeException("Brand not found"));
                product.setBrand(brand);
            }

            if(dto.getCategoryId() != null){
                Category category = categoryRepository.findById(dto.getCategoryId())
                        .orElseThrow(() -> new RuntimeException("Category not found"));
                product.setCategory(category);
            }

            product.setCreated_date(LocalDate.now());
            product.setCreated_time(LocalTime.now());
            product.setUpdated_date(LocalDate.now());
            product.setUpdated_time(LocalTime.now());

            return productRepository.save(product);
        }
    }

    //Get All Products
    public List<Product> getAllProduct(){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewProductPermission(userId)){
            throw new SecurityException("User does not have permission to view products.");
        }
        else {
            return productRepository.findByDeletedFalse();
        }
    }

    //Get products by id
    public Optional<Product> getProductById(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewProductPermission(userId)){
            throw new SecurityException("User does not have permission to view products.");
        }
        else {
            return productRepository.findById(id);
        }
    }

    //Update product
    public Product updateProduct(Long id, ProductUpdateDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateProductPermission(userId)){
            throw new SecurityException("User does not have the permission to update product.");
        }
        else{
            return productRepository.findById(id)
                    .map(product ->{
                        if(dto.getName() != null) product.setName(dto.getName());

                        //check if product code already exists before updating
                        if (dto.getCode() != null) {
                            boolean codeExists = productRepository
                                    .existsByCodeAndIdNot(dto.getCode(), product.getId());

                            if (codeExists) {
                                throw new RuntimeException(
                                        "The product code already exists: " + dto.getCode()
                                );
                            }
                            product.setCode(dto.getCode());
                        }

                        //check if brand exists or not before updating
                        if(dto.getBrandId() != null){
                            Brand brand = brandRepository.findById(dto.getBrandId())
                                    .orElseThrow(() -> new RuntimeException("Brand not found"));
                            product.setBrand(brand);
                        }

                        //check if category exists or not before updating
                        if(dto.getCategoryId() != null){
                            Category category = categoryRepository.findById(dto.getCategoryId())
                                    .orElseThrow(() -> new RuntimeException("Category not found"));
                            product.setCategory(category);
                        }

                        if(dto.getDescription() != null) product.setDescription(dto.getDescription());
                        if(dto.getStatus() != null) product.setStatus(dto.getStatus());

                        if(dto.getPrice() != null) {
                            product.setPrice(BigDecimal.valueOf(dto.getPrice()));
                        }

                        // Update new stock fields
                        if(dto.getOpeningStock() != null) {
                            product.setOpeningStock(BigDecimal.valueOf(dto.getOpeningStock()));
                        }

                        if(dto.getMinimumStockLevel() != null) {
                            product.setMinimumStockLevel(BigDecimal.valueOf(dto.getMinimumStockLevel()));
                        }

                        // Deprecated - keep for backward compatibility
                        if(dto.getStock() != null) {
                            product.setStock(dto.getStock());
                        }

                        product.setUpdated_date(LocalDate.now());
                        product.setUpdated_time(LocalTime.now());
                        product.setUpdated_by_id(userId);

                        return productRepository.save(product);

                    })
                    .orElseThrow(() -> new RuntimeException("Product not found with id " + id));
        }
    }

    //Delete Product
    public Product deleteProduct(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasDeleteProductPermission(userId)){
            throw new SecurityException("User does not have the permission to delete product.");
        }
        return productRepository.findById(id)
                .map(product -> {
                    product.setDeleted(true);
                    product.setDeletedById(userId);
                    product.setDeletedDate(LocalDate.now());
                    product.setDeletedTime(LocalTime.now());

                    return productRepository.save(product);
                })
                .orElseThrow(() -> new RuntimeException("Product not found with id " + id));
    }
}