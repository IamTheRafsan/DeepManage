package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.*;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.PurchaseRepository;
import com.digitalrangersbd.DeepManage.Repository.PurchaseReturnRepository;
import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Util.StockMovementHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.stream.Collectors;

@Service
@Transactional
public class PurchaseReturnService {

    private final PurchaseReturnRepository purchaseReturnRepository;
    private final PurchaseRepository purchaseRepository;
    private final RoleAuthorization roleAuthorization;
    private final StockManagementService stockManagementService;

    public PurchaseReturnService(PurchaseReturnRepository purchaseReturnRepository,
                                 PurchaseRepository purchaseRepository,
                                 RoleAuthorization roleAuthorization,
                                 StockManagementService stockManagementService) {
        this.purchaseReturnRepository = purchaseReturnRepository;
        this.purchaseRepository = purchaseRepository;
        this.roleAuthorization = roleAuthorization;
        this.stockManagementService = stockManagementService;
    }

    public PurchaseReturnResponseDto createPurchaseReturn(PurchaseReturnDto dto) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasCreatePurchasePermission(userId)) {
            throw new SecurityException("User does not have permission to create purchase return.");
        }

        if (dto.getReference() != null && purchaseReturnRepository.existsByReference(dto.getReference())) {
            throw new IllegalArgumentException("Purchase return reference already exists.");
        }

        Purchase purchase = purchaseRepository.findById(dto.getPurchaseId())
                .orElseThrow(() -> new IllegalArgumentException("Purchase not found with ID: " + dto.getPurchaseId()));

        if (purchase.isDeleted()) {
            throw new IllegalArgumentException("Cannot return items for a deleted purchase.");
        }

        if (purchase.getWarehouse() == null) {
            throw new IllegalArgumentException("Purchase has no warehouse; cannot return stock.");
        }

        PurchaseReturn purchaseReturn = new PurchaseReturn();
        purchaseReturn.setReference(dto.getReference());
        purchaseReturn.setPurchase(purchase);
        purchaseReturn.setReturnDate(dto.getReturnDate() != null ? dto.getReturnDate() : LocalDate.now());
        purchaseReturn.setReason(dto.getReason());
        
        purchaseReturn.setCreated_date(LocalDate.now());
        purchaseReturn.setCreated_time(LocalTime.now());
        purchaseReturn.setCreated_by_id(userId);

        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new IllegalArgumentException("Purchase return must contain at least one item.");
        }

        for (PurchaseReturnItemDto itemDto : dto.getItems()) {
            PurchaseItem purchaseItem = purchase.getPurchaseItem().stream()
                    .filter(pi -> pi.getId().equals(itemDto.getPurchaseItemId()))
                    .findFirst()
                    .orElseThrow(() -> new IllegalArgumentException("Purchase item not found in this purchase. PurchaseItem id: " + itemDto.getPurchaseItemId()));

            if (itemDto.getQuantity() <= 0) {
                throw new IllegalArgumentException("Return quantity must be greater than zero.");
            }
            if (itemDto.getQuantity() > purchaseItem.getQuantity()) {
                throw new IllegalArgumentException("Return quantity cannot be greater than purchased quantity.");
            }

            PurchaseReturnItem returnItem = new PurchaseReturnItem();
            returnItem.setPurchaseReturn(purchaseReturn);
            returnItem.setPurchaseItem(purchaseItem);
            returnItem.setProduct(purchaseItem.getProduct());
            returnItem.setPrice(purchaseItem.getPrice());
            returnItem.setQuantity(itemDto.getQuantity());

            purchaseReturn.getPurchaseReturnItems().add(returnItem);
        }

        PurchaseReturn saved = purchaseReturnRepository.save(purchaseReturn);
        
        recordReturnStockMovements(saved, "CREATE");

        return mapToResponseDto(saved);
    }

    public List<PurchaseReturnResponseDto> getAllPurchaseReturns() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewPurchasePermission(userId)) {
            throw new SecurityException("User does not have permission to view purchase returns.");
        }

        return purchaseReturnRepository.findByDeletedFalse().stream()
                .map(this::mapToResponseDto)
                .collect(Collectors.toList());
    }

    public PurchaseReturnResponseDto getPurchaseReturnById(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewPurchasePermission(userId)) {
            throw new SecurityException("User does not have permission to view purchase returns.");
        }

        PurchaseReturn purchaseReturn = purchaseReturnRepository.findById(id)
                .filter(pr -> !pr.isDeleted())
                .orElseThrow(() -> new IllegalArgumentException("Purchase return not found with ID: " + id));

        return mapToResponseDto(purchaseReturn);
    }

    public PurchaseReturnResponseDto updatePurchaseReturn(Long id, PurchaseReturnUpdateDto dto) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasUpdatePurchasePermission(userId)) {
            throw new SecurityException("User does not have permission to update purchase return.");
        }

        PurchaseReturn purchaseReturn = purchaseReturnRepository.findById(id)
                .filter(pr -> !pr.isDeleted())
                .orElseThrow(() -> new IllegalArgumentException("Purchase return not found or has been deleted. ID: " + id));

        if (dto.getReference() != null && !dto.getReference().equals(purchaseReturn.getReference()) &&
                purchaseReturnRepository.existsByReferenceAndIdNot(dto.getReference(), id)) {
            throw new IllegalArgumentException("Purchase return reference already exists.");
        }

        if (dto.getReference() != null) purchaseReturn.setReference(dto.getReference());
        if (dto.getReturnDate() != null) purchaseReturn.setReturnDate(dto.getReturnDate());
        if (dto.getReason() != null) purchaseReturn.setReason(dto.getReason());

        purchaseReturn.setUpdated_date(LocalDate.now());
        purchaseReturn.setUpdated_time(LocalTime.now());
        purchaseReturn.setUpdated_by_id(userId);

        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            reverseReturnStockMovements(purchaseReturn, "UPDATE-REVERSE");
            
            purchaseReturn.getPurchaseReturnItems().clear();

            Purchase purchase = purchaseReturn.getPurchase();
            for (PurchaseReturnItemDto itemDto : dto.getItems()) {
                PurchaseItem purchaseItem = purchase.getPurchaseItem().stream()
                        .filter(pi -> pi.getId().equals(itemDto.getPurchaseItemId()))
                        .findFirst()
                        .orElseThrow(() -> new IllegalArgumentException("Purchase item not found in this purchase. PurchaseItem id: " + itemDto.getPurchaseItemId()));

                if (itemDto.getQuantity() <= 0) {
                    throw new IllegalArgumentException("Return quantity must be greater than zero.");
                }
                if (itemDto.getQuantity() > purchaseItem.getQuantity()) {
                    throw new IllegalArgumentException("Return quantity cannot be greater than purchased quantity.");
                }

                PurchaseReturnItem returnItem = new PurchaseReturnItem();
                returnItem.setPurchaseReturn(purchaseReturn);
                returnItem.setPurchaseItem(purchaseItem);
                returnItem.setProduct(purchaseItem.getProduct());
                returnItem.setPrice(purchaseItem.getPrice());
                returnItem.setQuantity(itemDto.getQuantity());

                purchaseReturn.getPurchaseReturnItems().add(returnItem);
            }
        }

        PurchaseReturn saved = purchaseReturnRepository.save(purchaseReturn);
        
        if (dto.getItems() != null && !dto.getItems().isEmpty()) {
            recordReturnStockMovements(saved, "UPDATE");
        }

        return mapToResponseDto(saved);
    }

    public PurchaseReturn deletePurchaseReturn(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasDeletePurchasePermission(userId)) {
            throw new SecurityException("User does not have permission to delete purchase return.");
        }

        PurchaseReturn purchaseReturn = purchaseReturnRepository.findById(id)
                .filter(pr -> !pr.isDeleted())
                .orElseThrow(() -> new IllegalArgumentException("Purchase return not found or already deleted. ID: " + id));

        reverseReturnStockMovements(purchaseReturn, "DELETE");

        purchaseReturn.setDeleted(true);
        purchaseReturn.setDeletedDate(LocalDate.now());
        purchaseReturn.setDeletedTime(LocalTime.now());
        purchaseReturn.setDeletedById(userId);

        return purchaseReturnRepository.save(purchaseReturn);
    }

    private void recordReturnStockMovements(PurchaseReturn pr, String suffix) {
        Long warehouseId = pr.getPurchase().getWarehouse().getId();
        for (PurchaseReturnItem item : pr.getPurchaseReturnItems()) {
            StockMovementHelper.recordStockOut(
                stockManagementService,
                item.getProduct().getId(),
                warehouseId,
                null,
                StockMovementHelper.toBigDecimal(item.getQuantity()),
                StockTransactionType.PURCHASE_RETURN,
                pr.getReference(),
                "Purchase return",
                suffix + "-" + item.getPurchaseItem().getId()
            );
        }
    }

    private void reverseReturnStockMovements(PurchaseReturn pr, String suffix) {
        Long warehouseId = pr.getPurchase().getWarehouse().getId();
        for (PurchaseReturnItem item : pr.getPurchaseReturnItems()) {
            StockMovementHelper.reverseStockOut(
                stockManagementService,
                item.getProduct().getId(),
                warehouseId,
                null,
                StockMovementHelper.toBigDecimal(item.getQuantity()),
                StockTransactionType.PURCHASE_RETURN,
                pr.getReference(),
                "Purchase return (reversal)",
                suffix + "-" + item.getPurchaseItem().getId()
            );
        }
    }

    private PurchaseReturnResponseDto mapToResponseDto(PurchaseReturn pr) {
        PurchaseReturnResponseDto response = new PurchaseReturnResponseDto();
        response.setId(pr.getId());
        response.setReference(pr.getReference());
        response.setPurchaseId(pr.getPurchase().getId());
        response.setPurchaseReference(pr.getPurchase().getReference());
        response.setReturnDate(pr.getReturnDate());
        response.setReason(pr.getReason());

        BigDecimal totalAmount = BigDecimal.ZERO;
        float totalQuantity = 0;

        for (PurchaseReturnItem item : pr.getPurchaseReturnItems()) {
            PurchaseReturnItemResponseDto itemDto = new PurchaseReturnItemResponseDto();
            itemDto.setId(item.getId());
            itemDto.setPurchaseItemId(item.getPurchaseItem().getId());
            itemDto.setProductId(item.getProduct().getId());
            itemDto.setProductName(item.getProduct().getName());
            itemDto.setProductCode(item.getProduct().getCode());
            itemDto.setPrice(item.getPrice());
            itemDto.setQuantity(item.getQuantity());

            BigDecimal itemTotal = item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity()));
            itemDto.setTotal(itemTotal);

            totalAmount = totalAmount.add(itemTotal);
            totalQuantity += item.getQuantity();

            response.getItems().add(itemDto);
        }

        response.setTotalReturnAmount(totalAmount);
        response.setTotalReturnQuantity(totalQuantity);

        return response;
    }
}
