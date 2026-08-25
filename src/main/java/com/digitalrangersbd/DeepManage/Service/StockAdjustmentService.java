package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.StockAdjustmentDto;
import com.digitalrangersbd.DeepManage.Dto.StockAdjustmentUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.StockAdjustmentStatus;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.ResourceNotFoundException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional
public class StockAdjustmentService {

    private final StockAdjustmentRepository stockAdjustmentRepository;
    private final RoleAuthorization roleAuthorization;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final OutletRepository outletRepository;
    private final UserRepository userRepository;
    private final StockManagementService stockManagementService;

    public StockAdjustmentService(
            StockAdjustmentRepository stockAdjustmentRepository,
            RoleAuthorization roleAuthorization,
            ProductRepository productRepository,
            WarehouseRepository warehouseRepository,
            OutletRepository outletRepository,
            UserRepository userRepository,
            StockManagementService stockManagementService
    ) {
        this.stockAdjustmentRepository = stockAdjustmentRepository;
        this.roleAuthorization = roleAuthorization;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.outletRepository = outletRepository;
        this.userRepository = userRepository;
        this.stockManagementService = stockManagementService;
    }

    // Create new stock adjustment
    public StockAdjustment createStockAdjustment(StockAdjustmentDto dto) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasCreateStockAdjustmentPermission(userId)) {
            throw new SecurityException("User does not have permission to adjust stock");
        }

        if (dto.getStockItems() == null || dto.getStockItems().isEmpty()) {
            throw new BusinessValidationException("Stock adjustment must contain at least one item.");
        }

        StockAdjustment stockAdjustment = new StockAdjustment();
        stockAdjustment.setReference(dto.getReference());
        stockAdjustment.setAdjustmentType(dto.getAdjustmentType());
        stockAdjustment.setReason(dto.getReason());

        Warehouse warehouse = null;
        if (dto.getWarehouse() != null) {
            warehouse = warehouseRepository.findById(dto.getWarehouse())
                    .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found: " + dto.getWarehouse()));
            stockAdjustment.setWarehouse(warehouse);
        }

        Outlet outlet = null;
        if (dto.getOutlet() != null) {
            outlet = outletRepository.findById(dto.getOutlet())
                    .orElseThrow(() -> new ResourceNotFoundException("Outlet not found: " + dto.getOutlet()));
            stockAdjustment.setOutlet(outlet);
        }

        String adjustedByUserId = dto.getAdjustedBy() != null ? dto.getAdjustedBy() : userId;
        User user = userRepository.findById(adjustedByUserId)
                .orElse(null);
        stockAdjustment.setAdjustedBy(user);

        stockAdjustment.setCreated_date(LocalDate.now());
        stockAdjustment.setCreated_time(LocalTime.now());
        stockAdjustment.setUpdated_date(LocalDate.now());
        stockAdjustment.setUpdated_time(LocalTime.now());

        Set<Long> productIds = new HashSet<>();
        List<StockAdjustItem> itemsToSave = new ArrayList<>(dto.getStockItems());
        stockAdjustment.getStockItems().clear();

        for (StockAdjustItem item : itemsToSave) {
            if (item.getProduct() == null || item.getProduct().getId() == null) {
                throw new BusinessValidationException("Each adjustment item must specify a product.");
            }

            Long productId = item.getProduct().getId();
            if (productIds.contains(productId)) {
                throw new BusinessValidationException("Duplicate product in adjustment items: " + productId);
            }
            productIds.add(productId);

            Product product = productRepository.findById(productId)
                    .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + productId));

            item.setProduct(product);
            item.setStockAdjustment(stockAdjustment);
            stockAdjustment.getStockItems().add(item);
        }

        StockAdjustment savedAdjustment = stockAdjustmentRepository.save(stockAdjustment);

        // Deduct/Increase stock in ProductStock and Ledger
        applyStockMovements(savedAdjustment, warehouse, outlet);

        return savedAdjustment;
    }

    private void applyStockMovements(StockAdjustment adjustment, Warehouse warehouse, Outlet outlet) {
        StockAdjustmentStatus type = adjustment.getAdjustmentType();
        if (type == null) return;

        Long warehouseId = warehouse != null ? warehouse.getId() : null;
        Long outletId = outlet != null ? outlet.getId() : null;

        for (StockAdjustItem item : adjustment.getStockItems()) {
            Float qty = item.getAdjustQuantity();
            if (qty == null || qty <= 0) continue;

            Product product = item.getProduct();
            String reference = "ADJUSTMENT-" + adjustment.getId();

            if (type == StockAdjustmentStatus.INCREASE) {
                stockManagementService.recordStockMovement(com.digitalrangersbd.DeepManage.Dto.StockMovementRequest.builder()
                        .productId(product.getId())
                        .warehouseId(warehouseId)
                        .outletId(outletId)
                        .quantityIn(java.math.BigDecimal.valueOf(qty))
                        .quantityOut(java.math.BigDecimal.ZERO)
                        .transactionType(com.digitalrangersbd.DeepManage.Enum.StockTransactionType.POSITIVE_ADJUSTMENT)
                        .sourceReference(reference)
                        .reason(adjustment.getReason())
                        .allowNegative(true)
                        .idempotencyKey("ADJUSTMENT-INC-" + adjustment.getId() + "-" + product.getId())
                        .build());
            } else if (type == StockAdjustmentStatus.DECREASE) {
                stockManagementService.recordStockMovement(com.digitalrangersbd.DeepManage.Dto.StockMovementRequest.builder()
                        .productId(product.getId())
                        .warehouseId(warehouseId)
                        .outletId(outletId)
                        .quantityIn(java.math.BigDecimal.ZERO)
                        .quantityOut(java.math.BigDecimal.valueOf(qty))
                        .transactionType(com.digitalrangersbd.DeepManage.Enum.StockTransactionType.NEGATIVE_ADJUSTMENT)
                        .sourceReference(reference)
                        .reason(adjustment.getReason())
                        .allowNegative(true)
                        .idempotencyKey("ADJUSTMENT-DEC-" + adjustment.getId() + "-" + product.getId())
                        .build());
            }
        }
    }

    // Get all Stock adjustment
    public List<StockAdjustment> getAllStockAdjustment() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewStockAdjustmentPermission(userId)) {
            throw new SecurityException("User does not have permission to view stock adjustments");
        }
        return stockAdjustmentRepository.findByDeletedFalseOrderByIdDesc();
    }

    // Get stock adjustment by id
    public Optional<StockAdjustment> getStockAdjustmentById(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewStockAdjustmentPermission(userId)) {
            throw new SecurityException("User does not have permission to view stock adjustment");
        }
        return stockAdjustmentRepository.findByIdAndDeletedFalse(id);
    }

    // Update stock adjustment
    public StockAdjustment updateStockAdjustment(Long id, StockAdjustmentUpdateDto dto) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasUpdateStockAdjustmentPermission(userId)) {
            throw new SecurityException("User does not have permission to update stock adjustment");
        }

        return stockAdjustmentRepository.findById(id)
                .map(stockAdjustment -> {
                    if (dto.getAdjustmentType() != null) stockAdjustment.setAdjustmentType(dto.getAdjustmentType());
                    if (dto.getReason() != null) stockAdjustment.setReason(dto.getReason());

                    if (dto.getWarehouse() != null) {
                        Warehouse warehouse = warehouseRepository.findById(dto.getWarehouse())
                                .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found: " + dto.getWarehouse()));
                        stockAdjustment.setWarehouse(warehouse);
                    }

                    if (dto.getOutlet() != null) {
                        Outlet outlet = outletRepository.findById(dto.getOutlet())
                                .orElseThrow(() -> new ResourceNotFoundException("Outlet not found: " + dto.getOutlet()));
                        stockAdjustment.setOutlet(outlet);
                    }

                    if (dto.getAdjustedBy() != null) {
                        User user = userRepository.findById(dto.getAdjustedBy())
                                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + dto.getAdjustedBy()));
                        stockAdjustment.setAdjustedBy(user);
                    }

                    stockAdjustment.setUpdated_date(LocalDate.now());
                    stockAdjustment.setUpdated_time(LocalTime.now());

                    if (dto.getStockItems() != null) {
                        stockAdjustment.getStockItems().clear();

                        for (StockAdjustItem items : dto.getStockItems()) {
                            Product product = productRepository.findById(items.getProduct().getId())
                                    .orElseThrow(() -> new ResourceNotFoundException("Product with ID " + items.getProduct().getId() + " not found."));

                            items.setStockAdjustment(stockAdjustment);
                            items.setProduct(product);
                            stockAdjustment.getStockItems().add(items);
                        }
                    }

                    return stockAdjustmentRepository.save(stockAdjustment);
                })
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment ID not found: " + id));
    }

    // Delete Stock Adjustment (Soft Delete)
    public Boolean deleteStockAdjustment(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasDeleteStockAdjustmentPermission(userId)) {
            throw new SecurityException("User does not have permission to delete stock adjustment");
        }

        StockAdjustment adjustment = stockAdjustmentRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("Stock adjustment ID not found: " + id));

        adjustment.setDeleted(true);
        stockAdjustmentRepository.save(adjustment);
        return true;
    }
}
