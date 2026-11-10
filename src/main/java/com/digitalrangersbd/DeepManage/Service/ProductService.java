package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.ProductDto;
import com.digitalrangersbd.DeepManage.Dto.ProductUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Brand;
import com.digitalrangersbd.DeepManage.Entity.Category;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.ProductStock;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.BrandRepository;
import com.digitalrangersbd.DeepManage.Repository.CategoryRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Service
@Transactional
public class ProductService {

    private final ProductRepository productRepository;
    private final RoleAuthorization roleAuthorization;
    private final BrandRepository brandRepository;
    private final CategoryRepository categoryRepository;
    private final AuditLogService auditLogService;
    private final com.digitalrangersbd.DeepManage.Repository.PurchaseItemRepository purchaseItemRepository;
    private final com.digitalrangersbd.DeepManage.Repository.StockLedgerRepository stockLedgerRepository;
    private final com.digitalrangersbd.DeepManage.Repository.ProductStockRepository productStockRepository;
    private final com.digitalrangersbd.DeepManage.Repository.OutletRepository outletRepository;

    public ProductService(ProductRepository productRepository, RoleAuthorization roleAuthorization, BrandRepository brandRepository, CategoryRepository categoryRepository, AuditLogService auditLogService, com.digitalrangersbd.DeepManage.Repository.PurchaseItemRepository purchaseItemRepository, com.digitalrangersbd.DeepManage.Repository.StockLedgerRepository stockLedgerRepository, com.digitalrangersbd.DeepManage.Repository.ProductStockRepository productStockRepository, com.digitalrangersbd.DeepManage.Repository.OutletRepository outletRepository) {
        this.productRepository = productRepository;
        this.roleAuthorization = roleAuthorization;
        this.brandRepository = brandRepository;
        this.categoryRepository = categoryRepository;
        this.auditLogService = auditLogService;
        this.purchaseItemRepository = purchaseItemRepository;
        this.stockLedgerRepository = stockLedgerRepository;
        this.productStockRepository = productStockRepository;
        this.outletRepository = outletRepository;
    }

    /**
     * Returns combined available stock per product for a given outlet.
     * Stock = outlet-level stock (ProductStock with outlet=X) +
     *         the outlet's linked warehouse stock (ProductStock with warehouse=outlet.warehouseId).
     * Only products with combined stock > 0 are returned.
     */
    public java.util.Map<Long, java.math.BigDecimal> getPosStockForOutlet(Long outletId) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewProductPermission(userId)) {
            throw new SecurityException("User does not have permission to view products.");
        }

        // Find the outlet and its linked warehouse (may be null)
        com.digitalrangersbd.DeepManage.Entity.Outlet outlet = outletRepository.findById(outletId)
                .orElseThrow(() -> new RuntimeException("Outlet not found: " + outletId));
        Long warehouseId = (outlet.getWarehouse() != null) ? outlet.getWarehouse().getId() : null;

        // Fetch all ProductStock rows for this outlet
        List<ProductStock> outletStocks = productStockRepository.findByOutletId(outletId);
        // Fetch all ProductStock rows for the linked warehouse (if any)
        List<ProductStock> warehouseStocks = (warehouseId != null)
                ? productStockRepository.findByWarehouseId(warehouseId)
                : java.util.Collections.emptyList();

        // Aggregate: sum both sources per product
        java.util.Map<Long, java.math.BigDecimal> stockMap = new HashMap<>();
        for (ProductStock ps : outletStocks) {
            Long productId = ps.getProduct().getId();
            stockMap.merge(productId, ps.getCurrentStock() != null ? ps.getCurrentStock() : java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        }
        for (ProductStock ps : warehouseStocks) {
            Long productId = ps.getProduct().getId();
            stockMap.merge(productId, ps.getCurrentStock() != null ? ps.getCurrentStock() : java.math.BigDecimal.ZERO, java.math.BigDecimal::add);
        }

        // Only return products with combined stock > 0
        stockMap.entrySet().removeIf(e -> e.getValue().compareTo(java.math.BigDecimal.ZERO) <= 0);
        return stockMap;
    }

    public List<com.digitalrangersbd.DeepManage.Dto.LocationStockDto> getProductStockBreakdown(Long productId) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewProductPermission(userId)) {
            throw new SecurityException("User does not have permission to view products.");
        }
        List<com.digitalrangersbd.DeepManage.Entity.ProductStock> stocks = productStockRepository.findAllByProductId(productId);
        return stocks.stream().map(s -> {
            com.digitalrangersbd.DeepManage.Dto.LocationStockDto dto = new com.digitalrangersbd.DeepManage.Dto.LocationStockDto();
            if (s.getWarehouse() != null) {
                dto.setLocationType("WAREHOUSE");
                dto.setLocationId(s.getWarehouse().getId());
                dto.setLocationName(s.getWarehouse().getName());
            } else if (s.getOutlet() != null) {
                dto.setLocationType("OUTLET");
                dto.setLocationId(s.getOutlet().getId());
                dto.setLocationName(s.getOutlet().getName());
            }
            dto.setStock(s.getCurrentStock());
            return dto;
        }).collect(Collectors.toList());
    }

    //Create new product
    public Product createProduct(ProductDto dto){

        String userId = UserContext.getUserId();

        if(!roleAuthorization.hasCreateProductPermission(userId)){
            throw new SecurityException("User do not have the permission to create product");
        }
        if (productRepository.existsByCode(dto.getCode())) {
            throw new DuplicateResourceException("Product code '" + dto.getCode() + "' already exists. Please use a different code.");
        }
        if (dto.getBrandId() != null && !brandRepository.existsById(dto.getBrandId())) {
            throw new BusinessValidationException("The selected brand does not exist. Please choose a valid brand.");
        }
        if (dto.getCategoryId() == null) {
            throw new BusinessValidationException("Category is required. Please select a category.");
        }
        if (!categoryRepository.existsById(dto.getCategoryId())) {
            throw new BusinessValidationException("The selected category does not exist. Please choose a valid category.");
        }
        else{
            Product product = new Product();
            product.setName(dto.getName());
            product.setCode(dto.getCode());
            product.setDescription(dto.getDescription());
            product.setStatus(dto.getStatus());

            // Convert to BigDecimal if needed
            if (dto.getPrice() != null) {
                product.setPrice(dto.getPrice());
            }

            if (dto.getCostPrice() != null) {
                product.setCostPrice(dto.getCostPrice());
            } else {
                product.setCostPrice(dto.getPrice() != null ? dto.getPrice() : BigDecimal.ZERO);
            }

            // Opening stock and minimum stock level (new fields)
            if (dto.getOpeningStock() != null) {
                product.setOpeningStock(dto.getOpeningStock());
            } else {
                product.setOpeningStock(BigDecimal.ZERO);
            }

            if (dto.getMinimumStockLevel() != null) {
                product.setMinimumStockLevel(dto.getMinimumStockLevel());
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

            Product savedProduct = productRepository.save(product);
            
            Map<String, Object> state = new HashMap<>();
            state.put("name", savedProduct.getName());
            state.put("code", savedProduct.getCode());
            auditLogService.logChange("PRODUCT", savedProduct.getId(), "CREATE", null, state);
            
            return savedProduct;
        }
    }

    //Get All Products
    public Page<Product> getAllProduct(String searchQuery, boolean showDeleted, Pageable pageable){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewProductPermission(userId)){
            throw new SecurityException("User does not have permission to view products.");
        }
        else {
            if (searchQuery != null && !searchQuery.trim().isEmpty()) {
                return productRepository.searchProducts(searchQuery.trim(), showDeleted, pageable);
            }
            return productRepository.findByDeletedOrderByIdDesc(showDeleted, pageable);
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

    //Get product by barcode
    public Optional<Product> getProductByBarcode(String barcode){
        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewProductPermission(userId)){
            throw new SecurityException("User does not have permission to view products.");
        }
        return productRepository.findByBarcodeAndDeletedFalse(barcode);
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
                                throw new DuplicateResourceException(
                                        "Product code '" + dto.getCode() + "' already exists. Please use a different code."
                                );
                            }
                            product.setCode(dto.getCode());
                        }

                        //check if brand exists or not before updating
                        if(dto.getBrandId() != null){
                            Brand brand = brandRepository.findById(dto.getBrandId())
                                    .orElseThrow(() -> new BusinessValidationException("The selected brand does not exist. Please choose a valid brand."));
                            product.setBrand(brand);
                        }

                        //check if category exists or not before updating
                        if(dto.getCategoryId() != null){
                            Category category = categoryRepository.findById(dto.getCategoryId())
                                    .orElseThrow(() -> new BusinessValidationException("The selected category does not exist. Please choose a valid category."));
                            product.setCategory(category);
                        }

                        if(dto.getDescription() != null) product.setDescription(dto.getDescription());
                        if(dto.getStatus() != null) product.setStatus(dto.getStatus());

                        if(dto.getPrice() != null) {
                            product.setPrice(dto.getPrice());
                        }

                        // costPrice — only update if provided
                        if (dto.getCostPrice() != null) {
                            product.setCostPrice(dto.getCostPrice());
                        }

                        // Update new stock fields
                        if(dto.getOpeningStock() != null) {
                            product.setOpeningStock(dto.getOpeningStock());
                        }

                        if(dto.getMinimumStockLevel() != null) {
                            product.setMinimumStockLevel(dto.getMinimumStockLevel());
                        }

                        // Deprecated - keep for backward compatibility
                        if(dto.getStock() != null) {
                            product.setStock(dto.getStock());
                        }

                        product.setUpdated_date(LocalDate.now());
                        product.setUpdated_time(LocalTime.now());
                        product.setUpdated_by_id(userId);

                        Map<String, Object> oldState = new HashMap<>();
                        oldState.put("name", product.getName());
                        oldState.put("code", product.getCode());
                        
                        Product savedProduct = productRepository.save(product);
                        
                        Map<String, Object> newState = new HashMap<>();
                        newState.put("name", savedProduct.getName());
                        newState.put("code", savedProduct.getCode());
                        
                        auditLogService.logChange("PRODUCT", savedProduct.getId(), "UPDATE", oldState, newState);
                        return savedProduct;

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
        if (purchaseItemRepository.existsByProductId(id) || stockLedgerRepository.existsByProductId(id)) {
            throw new BusinessValidationException("Cannot delete product because it has associated transaction history (Purchases, Sales, or Stock Adjustments).");
        }

        return productRepository.findById(id)
                .map(product -> {
                    Map<String, Object> oldState = new HashMap<>();
                    oldState.put("name", product.getName());
                    oldState.put("code", product.getCode());
                    
                    product.setDeleted(true);
                    product.setDeletedById(userId);
                    product.setDeletedDate(LocalDate.now());
                    product.setDeletedTime(LocalTime.now());

                    Product savedProduct = productRepository.save(product);
                    auditLogService.logChange("PRODUCT", savedProduct.getId(), "DELETE", oldState, null);
                    return savedProduct;
                })
                .orElseThrow(() -> new RuntimeException("Product not found with id " + id));
    }

    public Product uploadImage(Long id, MultipartFile file) {
        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasUpdateProductPermission(userId)){
            throw new SecurityException("User does not have the permission to update product");
        }
        
        Product product = productRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Product not found with id " + id));
        
        try {
            // Sanitize filename to prevent path traversal
            String originalFilename = file.getOriginalFilename();
            if (originalFilename == null || originalFilename.isBlank()) {
                throw new RuntimeException("Invalid file name");
            }
            String safeFilename = Paths.get(originalFilename).getFileName().toString();

            // Very simple stub for saving locally
            Path uploadDir = Paths.get("uploads/products");
            if (!Files.exists(uploadDir)) {
                Files.createDirectories(uploadDir);
            }
            Path filePath = uploadDir.resolve(safeFilename);
            Files.copy(file.getInputStream(), filePath, java.nio.file.StandardCopyOption.REPLACE_EXISTING);
            product.setImageUrl("/uploads/products/" + safeFilename);
            return productRepository.save(product);
        } catch (Exception e) {
            throw new RuntimeException("Could not upload image", e);
        }
    }
}