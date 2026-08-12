package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.StockTransferDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferItemDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferItemResponseDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferResponseDto;
import com.digitalrangersbd.DeepManage.Dto.StockTransferUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Outlet;
import com.digitalrangersbd.DeepManage.Entity.Product;
import com.digitalrangersbd.DeepManage.Entity.StockTransfer;
import com.digitalrangersbd.DeepManage.Entity.StockTransferItem;
import com.digitalrangersbd.DeepManage.Entity.User;
import com.digitalrangersbd.DeepManage.Entity.Warehouse;
import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.Exception.InvalidStockOperationException;
import com.digitalrangersbd.DeepManage.Repository.OutletRepository;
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
    private final UserRepository userRepository;
    private final StockManagementService stockManagementService;
    private final RoleAuthorization roleAuthorization;

    @Autowired
    public StockTransferService(
            StockTransferRepository stockTransferRepository,
            WarehouseRepository warehouseRepository,
            OutletRepository outletRepository,
            ProductRepository productRepository,
            UserRepository userRepository,
            StockManagementService stockManagementService,
            RoleAuthorization roleAuthorization) {
        this.stockTransferRepository = stockTransferRepository;
        this.warehouseRepository = warehouseRepository;
        this.outletRepository = outletRepository;
        this.productRepository = productRepository;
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
            throw new RuntimeException("Stock Transfer with reference " + reference + " already exists.");
        }

        Warehouse fromWarehouse = warehouseRepository.findById(dto.getFromWarehouseId())
                .orElseThrow(() -> new RuntimeException("Source warehouse not found"));
        
        if (fromWarehouse.isDeleted()) {
            throw new RuntimeException("Source warehouse is deleted");
        }

        Outlet toOutlet = outletRepository.findById(dto.getToOutletId())
                .orElseThrow(() -> new RuntimeException("Destination outlet not found"));

        if (toOutlet.isDeleted()) {
            throw new RuntimeException("Destination outlet is deleted");
        }
        
        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new RuntimeException("Transfer items cannot be empty");
        }

        User transferredBy = userRepository.findById(dto.getTransferredBy() != null ? dto.getTransferredBy() : userId)
                .orElseThrow(() -> new RuntimeException("User not found"));

        StockTransfer transfer = new StockTransfer();
        transfer.setReference(reference);
        transfer.setFromWarehouse(fromWarehouse);
        transfer.setToOutlet(toOutlet);
        transfer.setTransferDate(dto.getTransferDate() != null ? dto.getTransferDate() : LocalDate.now());
        transfer.setReason(dto.getReason());
        transfer.setTransferredBy(transferredBy);

        transfer.setCreated_date(LocalDate.now());
        transfer.setCreated_time(LocalTime.now());
        transfer.setCreated_by_id(userId);

        List<StockTransferItem> items = new ArrayList<>();
        for (StockTransferItemDto itemDto : dto.getItems()) {
            if (itemDto.getQuantity() == null || itemDto.getQuantity().compareTo(BigDecimal.ZERO) <= 0) {
                throw new RuntimeException("Transfer quantity must be greater than zero");
            }
            Product product = productRepository.findById(itemDto.getProductId())
                    .orElseThrow(() -> new RuntimeException("Product not found"));

            StockTransferItem item = new StockTransferItem();
            item.setStockTransfer(transfer);
            item.setProduct(product);
            item.setQuantity(itemDto.getQuantity());
            items.add(item);
        }
        transfer.setItems(items);

        StockTransfer savedTransfer = stockTransferRepository.save(transfer);

        // Record stock movements
        for (StockTransferItem item : savedTransfer.getItems()) {
            String itemIdStr = String.valueOf(item.getId());
            
            StockMovementHelper.recordStockOut(
                    stockManagementService,
                    item.getProduct().getId(),
                    fromWarehouse.getId(),
                    null,
                    item.getQuantity(),
                    StockTransactionType.STOCK_TRANSFER_OUT,
                    savedTransfer.getReference(),
                    "Stock transfer to outlet " + toOutlet.getName(),
                    itemIdStr
            );

            StockMovementHelper.recordStockIn(
                    stockManagementService,
                    item.getProduct().getId(),
                    null,
                    toOutlet.getId(),
                    item.getQuantity(),
                    StockTransactionType.STOCK_TRANSFER_IN,
                    savedTransfer.getReference(),
                    "Stock transfer from warehouse " + fromWarehouse.getName(),
                    itemIdStr
            );
        }

        return mapToResponseDto(savedTransfer);
    }

    public List<StockTransferResponseDto> getAllStockTransfers() {
        String userId = UserContext.getUserId();
        roleAuthorization.requirePermission(userId, Permission.VIEW_STOCK);

        return stockTransferRepository.findByDeletedFalse().stream()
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

        if (dto.getToOutletId() != null && !dto.getToOutletId().equals(transfer.getToOutlet().getId())) {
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
        for (StockTransferItem item : transfer.getItems()) {
            String itemIdStr = String.valueOf(item.getId());
            
            StockMovementHelper.reverseStockIn(
                    stockManagementService,
                    item.getProduct().getId(),
                    null,
                    transfer.getToOutlet().getId(),
                    item.getQuantity(),
                    StockTransactionType.STOCK_TRANSFER_IN,
                    transfer.getReference(),
                    "Transfer deleted",
                    itemIdStr
            );

            StockMovementHelper.reverseStockOut(
                    stockManagementService,
                    item.getProduct().getId(),
                    transfer.getFromWarehouse().getId(),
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
        
        if (transfer.getToOutlet() != null) {
            dto.setToOutletId(transfer.getToOutlet().getId());
            dto.setToOutletName(transfer.getToOutlet().getName());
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
