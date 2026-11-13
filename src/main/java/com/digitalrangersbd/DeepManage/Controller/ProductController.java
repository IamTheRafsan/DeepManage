package com.digitalrangersbd.DeepManage.Controller;


import com.digitalrangersbd.DeepManage.Dto.ProductBulkImportResultDto;
import com.digitalrangersbd.DeepManage.Dto.ProductDto;
import com.digitalrangersbd.DeepManage.Dto.ProductUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.GlobalExceptionHandler.ErrorResponse;
import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Service.ProductBulkImportService;
import com.digitalrangersbd.DeepManage.Service.ProductService;
import jakarta.validation.Valid;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.web.multipart.MultipartFile;
import java.util.function.BinaryOperator;

@RestController
@RequestMapping("/product")
public class ProductController {

    private final ProductService productService;
    private final ProductBulkImportService productBulkImportService;
    private final RoleAuthorization roleAuthorization;

    public ProductController(ProductService productService,
                             ProductBulkImportService productBulkImportService,
                             RoleAuthorization roleAuthorization) {
        this.productService = productService;
        this.productBulkImportService = productBulkImportService;
        this.roleAuthorization = roleAuthorization;
    }

    // Download sample template for tenant user
    @GetMapping("/sample-template")
    public ResponseEntity<byte[]> downloadSampleTemplate(
            @RequestParam(value = "format", defaultValue = "xlsx") String format) {
        if ("csv".equalsIgnoreCase(format)) {
            byte[] csvBytes = productBulkImportService.generateSampleCsv();
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"shopaide_sample_grocery_products.csv\"")
                    .contentType(MediaType.parseMediaType("text/csv; charset=UTF-8"))
                    .body(csvBytes);
        } else {
            byte[] xlsxBytes = productBulkImportService.generateSampleExcel();
            return ResponseEntity.ok()
                    .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"shopaide_sample_grocery_products.xlsx\"")
                    .contentType(MediaType.parseMediaType("application/vnd.openxmlformats-officedocument.spreadsheetml.sheet"))
                    .body(xlsxBytes);
        }
    }

    // Bulk upload products for logged-in tenant
    @PostMapping(value = "/bulk-upload", consumes = MediaType.MULTIPART_FORM_DATA_VALUE)
    public ResponseEntity<?> bulkUploadProducts(@RequestParam("file") MultipartFile file) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasCreateProductPermission(userId)) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(),
                            "User does not have permission to create products.", LocalDateTime.now().toString())
            );
        }

        if (file == null || file.isEmpty()) {
            return ResponseEntity.badRequest().body("File is required and cannot be empty.");
        }

        String tenantId = TenantContext.requireTenantId();
        ProductBulkImportResultDto result = productBulkImportService.importProducts(tenantId, file);
        return ResponseEntity.ok(result);
    }

    //Create new product
    @PostMapping("/add")
    public ResponseEntity<?> createProduct(@Valid @RequestBody ProductDto dto){

        try{
            Product createdProduct = productService.createProduct(dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(createdProduct);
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

    //Get all products
    @GetMapping("/view")
    public ResponseEntity<Page<Product>> getAllProduct(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @RequestParam(required = false) String searchQuery,
            @RequestParam(defaultValue = "false") boolean showDeleted){
        try {
            Pageable pageable = PageRequest.of(page, size);
            return ResponseEntity.ok(productService.getAllProduct(searchQuery, showDeleted, pageable));
        }
        catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.ok(Page.empty());
        }
    }

    // POS stock availability: returns Map<productId, combinedStock> for a given outlet.
    // Combined stock = outlet-level stock + the outlet's connected warehouse stock.
    @GetMapping("/pos-stock")
    public ResponseEntity<java.util.Map<Long, java.math.BigDecimal>> getPosStock(
            @RequestParam Long outletId) {
        try {
            return ResponseEntity.ok(productService.getPosStockForOutlet(outletId));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(java.util.Collections.emptyMap());
        }
    }

    //Get Products by id
    @GetMapping("/view/{id}")
    public ResponseEntity<Product> getProductById(@PathVariable Long id){
        try{
            return ResponseEntity.of(productService.getProductById(id));
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Get product stock breakdown by location
    @GetMapping("/{id}/stock-breakdown")
    public ResponseEntity<List<com.digitalrangersbd.DeepManage.Dto.LocationStockDto>> getProductStockBreakdown(@PathVariable Long id){
        try{
            return ResponseEntity.ok(productService.getProductStockBreakdown(id));
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Get Product by barcode
    @GetMapping("/barcode/{barcode}")
    public ResponseEntity<Product> getProductByBarcode(@PathVariable String barcode){
        try{
            return ResponseEntity.of(productService.getProductByBarcode(barcode));
        }catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch (Exception e){
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Update Product
    @PutMapping("/update/{id}")
    public ResponseEntity<?> updateProduct(@PathVariable Long id, @RequestBody ProductUpdateDto dto){

        try{
            Product updatedProduct = productService.updateProduct(id, dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(updatedProduct);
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

    //Delete Product
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<?> deleteProduct(@PathVariable Long id){

        try{
            Product deletedProduct = productService.deleteProduct(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (BusinessValidationException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (Exception e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }

    //Upload Product Image
    @PostMapping("/{id}/image")
    public ResponseEntity<Product> uploadImage(@PathVariable Long id, @RequestParam("file") MultipartFile file) {
        try {
            return ResponseEntity.ok(productService.uploadImage(id, file));
        } catch (SecurityException e){
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e){
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
    }
}
