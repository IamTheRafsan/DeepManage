package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.StockTransferDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferItemDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferItemResponseDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferResponseDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.Exception.InvalidStockOperationException;
import com.digitalrangersbd.DeepManage.Repository.OutletRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductStockRepository;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import com.digitalrangersbd.DeepManage.Repository.StockTransferRepository;
import com.digitalrangersbd.DeepManage.Repository.UserRepository;
import com.digitalrangersbd.DeepManage.Repository.WarehouseRepository;
import com.digitalrangersbd.DeepManage.Util.StockMovementHelper;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@Transactional
public class StockTransferService {

    private final StockTransferRepository stockTransferRepository;
    private final WarehouseRepository warehouseRepository;
    private final OutletRepository outletRepository;
    private final ProductRepository productRepository;
    private final ProductStockRepository productStockRepository;
    private final UserRepository userRepository;
    private final StockManagementService stockManagementService;
    private final RoleAuthorization roleAuthorization;

    @Autowired
    public StockTransferService(
            StockTransferRepository stockTransferRepository,
            WarehouseRepository warehouseRepository,
            OutletRepository outletRepository,
            ProductRepository productRepository,
            ProductStockRepository productStockRepository,
            UserRepository userRepository,
            StockManagementService stockManagementService,
            RoleAuthorization roleAuthorization) {
        this.stockTransferRepository = stockTransferRepository;
        this.warehouseRepository = warehouseRepository;
        this.outletRepository = outletRepository;
        this.productRepository = productRepository;
        this.productStockRepository = productStockRepository;
        this.userRepository = userRepository;
        this.stockManagementService = stockManagementService;
        this.roleAuthorization = roleAuthorization;
    }

    public StockTransferResponseDto createStockTransfer(StockTransferDto dto) {
        String userId = UserContext.getUserId();
        roleAuthorization.requirePermission(userId, Permission.CREATE_STOCK);

        String reference = dto.getReference();
        if (reference == null || reference.trim().isEmpty()) {
            reference = "TRF-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);
        } else if (stockTransferRepository.existsByReference(reference)) {
            throw new InvalidStockOperationException("Stock Transfer with reference '" + reference + "' already exists.");
        }

        if (dto.getFromWarehouseId() == null) {
            throw new InvalidStockOperationException("Source warehouse is required for stock transfer.");
        }

        Warehouse fromWarehouse = warehouseRepository.findById(dto.getFromWarehouseId())
                .orElseThrow(() -> new InvalidStockOperationException("Source warehouse not found"));
        if (fromWarehouse.isDeleted()) {
            throw new InvalidStockOperationException("Source warehouse is deleted");
        }

        if (dto.getToWarehouseId() == null) {
            throw new InvalidStockOperationException("Destination warehouse is required for stock transfer.");
        }

        Warehouse toWarehouse = warehouseRepository.findById(dto.getToWarehouseId())
                .orElseThrow(() -> new InvalidStockOperationException("Destination warehouse not found"));
        if (toWarehouse.isDeleted()) {
            throw new InvalidStockOperationException("Destination warehouse is deleted");
        }

        if (toWarehouse.getId().equals(fromWarehouse.getId())) {
            throw new InvalidStockOperationException("Source and Destination warehouses cannot be the same.");
        }

        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new InvalidStockOperationException("Transfer items cannot be empty");
        }

        // Prevent duplicate products in transfer request
        java.util.Set<Long> productIds = new java.util.HashSet<>();
        for (StockTransferItemDto itemDto : dto.getItems()) {
            if (!productIds.add(itemDto.getProductId())) {
                throw new InvalidStockOperationException("Duplicate products are not allowed in a single transfer request.");
            }
        }

        String transferredByUserId = dto.getTransferredBy() != null ? dto.getTransferredBy() : userId;
        User transferredBy = userRepository.findById(transferredByUserId).orElse(null);

        StockTransfer transfer = new StockTransfer();
        transfer.setReference(reference);
        transfer.setFromWarehouse(fromWarehouse);
        transfer.setToWarehouse(toWarehouse);
        transfer.setTransferDate(dto.getTransferDate() != null ? dto.getTransferDate() : LocalDate.now());
        transfer.setReason(dto.getReason());
        transfer.setTransferredBy(transferredBy);

        transfer.setCreated_date(LocalDate.now());
        transfer.setCreated_time(LocalTime.now());
        transfer.setCreated_by_id(userId);

        List<StockTransferItem> items = new ArrayList<>();
        for (StockTransferItemDto itemDto : dto.getItems()) {
            if (itemDto.getQuantity() == null || itemDto.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new InvalidStockOperationException("Transfer quantity must be greater than zero");
            }
            Product product = productRepository.findById(itemDto.getProductId())
                    .orElseThrow(() -> new InvalidStockOperationException("Product not found: " + itemDto.getProductId()));

            // Validate that the item exists and has sufficient stock in the source warehouse
            List<ProductStock> sourceStocks = productStockRepository.findByProductAndWarehouseAndOutletForUpdate(
                    product.getId(), fromWarehouse.getId(), null);
            BigDecimal currentStock = (sourceStocks != null && !sourceStocks.isEmpty()) 
                    ? sourceStocks.get(0).getCurrentStock() 
                    : BigDecimal.ZERO;

            if (currentStock.compareTo(itemDto.getQuantity()) < 0) {
                throw new InvalidStockOperationException(
                        String.format("Insufficient stock for '%s' in warehouse '%s'. Available: %s, Requested: %s",
                                product.getName(), fromWarehouse.getName(), currentStock, itemDto.getQuantity())
                );
            }

            StockTransferItem item = new StockTransferItem();
            item.setStockTransfer(transfer);
            item.setProduct(product);
            item.setQuantity(itemDto.getQuantity());
            items.add(item);
        }
        transfer.setItems(items);

        StockTransfer savedTransfer = stockTransferRepository.save(transfer);

        // Record stock movements
        String fromLocName = fromWarehouse.getName();
        String toLocName = toWarehouse.getName();

        Long fromWId = fromWarehouse.getId();
        Long toWId = toWarehouse.getId();

        for (StockTransferItem item : savedTransfer.getItems()) {
            String itemIdStr = String.valueOf(item.getId());
            
            StockMovementHelper.recordStockOut(
                    stockManagementService,
                    item.getProduct().getId(),
                    fromWId,
                    null,
                    item.getQuantity(),
                    StockTransactionType.STOCK_TRANSFER_OUT,
                    savedTransfer.getReference(),
                    "Stock transfer to " + toLocName,
                    itemIdStr
            );

            StockMovementHelper.recordStockIn(
                    stockManagementService,
                    item.getProduct().getId(),
                    toWId,
                    null,
                    item.getQuantity(),
                    StockTransactionType.STOCK_TRANSFER_IN,
                    savedTransfer.getReference(),
                    "Stock transfer from " + fromLocName,
                    itemIdStr
            );
        }

        return mapToResponseDto(savedTransfer);
    }

    public List<StockTransferResponseDto> getAllStockTransfers() {
        String userId = UserContext.getUserId();
        roleAuthorization.requirePermission(userId, Permission.VIEW_STOCK);

        return stockTransferRepository.findByDeletedFalseOrderByIdDesc().stream()
                .map(this::mapToResponseDto)
                .collect(Collectors.toList());
    }

    public StockTransferResponseDto getStockTransferById(Long id) {
        String userId = UserContext.getUserId();
        roleAuthorization.requirePermission(userId, Permission.VIEW_STOCK);

        StockTransfer transfer = stockTransferRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Stock Transfer not found"));

        if (transfer.isDeleted()) {
            throw new RuntimeException("Stock Transfer is deleted");
        }

        return mapToResponseDto(transfer);
    }

    public StockTransferResponseDto updateStockTransfer(Long id, StockTransferUpdateDto dto) {
        String userId = UserContext.getUserId();
        roleAuthorization.requirePermission(userId, Permission.UPDATE_STOCK);

        StockTransfer transfer = stockTransferRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Stock Transfer not found"));

        if (transfer.isDeleted()) {
            throw new RuntimeException("Cannot update a deleted stock transfer");
        }

        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            throw new InvalidStockOperationException("Delete and recreate the transfer to change items or locations");
        }
        
        if (dto.getFromWarehouseId() != null && !dto.getFromWarehouseId().equals(transfer.getFromWarehouse().getId())) {
            throw new InvalidStockOperationException("Delete and recreate the transfer to change items or locations");
        }

        if (dto.getToOutletId() != null && transfer.getToOutlet() != null
                && !dto.getToOutletId().equals(transfer.getToOutlet().getId())) {
            throw new InvalidStockOperationException("Delete and recreate the transfer to change items or locations");
        }

        if (dto.getReference() != null && !dto.getReference().equals(transfer.getReference())) {
            if (stockTransferRepository.existsByReferenceAndIdNot(dto.getReference(), id)) {
                throw new RuntimeException("Reference already exists");
            }
            transfer.setReference(dto.getReference());
        }

        if (dto.getTransferDate() != null) {
            transfer.setTransferDate(dto.getTransferDate());
        }
        
        if (dto.getReason() != null) {
            transfer.setReason(dto.getReason());
        }

        transfer.setUpdated_date(LocalDate.now());
        transfer.setUpdated_time(LocalTime.now());
        transfer.setUpdated_by_id(userId);

        StockTransfer saved = stockTransferRepository.save(transfer);
        return mapToResponseDto(saved);
    }

    public StockTransfer deleteStockTransfer(Long id) {
        String userId = UserContext.getUserId();
        roleAuthorization.requirePermission(userId, Permission.DELETE_STOCK);

        StockTransfer transfer = stockTransferRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Stock Transfer not found"));

        if (transfer.isDeleted()) {
            throw new RuntimeException("Stock Transfer is already deleted");
        }

        // Reverse stock movements
        Long fromWId = transfer.getFromWarehouse() != null ? transfer.getFromWarehouse().getId() : null;
        Long toWId = transfer.getToWarehouse() != null ? transfer.getToWarehouse().getId() : null;

        for (StockTransferItem item : transfer.getItems()) {
            String itemIdStr = String.valueOf(item.getId());
            
            StockMovementHelper.reverseStockIn(
                    stockManagementService,
                    item.getProduct().getId(),
                    toWId,
                    null,
                    item.getQuantity(),
                    StockTransactionType.STOCK_TRANSFER_IN,
                    transfer.getReference(),
                    "Transfer deleted",
                    itemIdStr
            );

            StockMovementHelper.reverseStockOut(
                    stockManagementService,
                    item.getProduct().getId(),
                    fromWId,
                    null,
                    item.getQuantity(),
                    StockTransactionType.STOCK_TRANSFER_OUT,
                    transfer.getReference(),
                    "Transfer deleted",
                    itemIdStr
            );
        }

        transfer.setDeleted(true);
        transfer.setDeletedDate(LocalDate.now());
        transfer.setDeletedTime(LocalTime.now());
        transfer.setDeletedById(userId);

        return stockTransferRepository.save(transfer);
    }

    private StockTransferResponseDto mapToResponseDto(StockTransfer transfer) {
        StockTransferResponseDto dto = new StockTransferResponseDto();
        dto.setId(transfer.getId());
        dto.setReference(transfer.getReference());
        
        if (transfer.getFromWarehouse() != null) {
            dto.setFromWarehouseId(transfer.getFromWarehouse().getId());
            dto.setFromWarehouseName(transfer.getFromWarehouse().getName());
        }

        if (transfer.getToWarehouse() != null) {
            dto.setToWarehouseId(transfer.getToWarehouse().getId());
            dto.setToWarehouseName(transfer.getToWarehouse().getName());
        }
        
        dto.setTransferDate(transfer.getTransferDate());
        dto.setReason(transfer.getReason());
        
        if (transfer.getTransferredBy() != null) {
            dto.setTransferredById(transfer.getTransferredBy().getUser_id());
            dto.setTransferredByName((transfer.getTransferredBy().getFirstName() != null ? transfer.getTransferredBy().getFirstName() : "") + " " + 
                                     (transfer.getTransferredBy().getLastName() != null ? transfer.getTransferredBy().getLastName() : ""));
        }

        if (transfer.getItems() != null) {
            List<StockTransferItemResponseDto> itemDtos = transfer.getItems().stream().map(item -> {
                StockTransferItemResponseDto itemDto = new StockTransferItemResponseDto();
                itemDto.setId(item.getId());
                itemDto.setProductId(item.getProduct().getId());
                itemDto.setProductName(item.getProduct().getName());
                itemDto.setProductCode(item.getProduct().getCode());
                itemDto.setQuantity(item.getQuantity());
                return itemDto;
            }).collect(Collectors.toList());
            dto.setItems(itemDtos);
        }
        
        return dto;
    }
}
