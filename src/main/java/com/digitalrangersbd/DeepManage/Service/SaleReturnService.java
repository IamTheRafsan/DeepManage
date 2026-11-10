package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.*;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.ProductRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleRepository;
import com.digitalrangersbd.DeepManage.Repository.SaleReturnRepository;
import com.digitalrangersbd.DeepManage.Util.StockMovementHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

@Service
@Transactional
public class SaleReturnService {

    private final SaleReturnRepository saleReturnRepository;
    private final SaleRepository saleRepository;
    private final ProductRepository productRepository;
    private final RoleAuthorization roleAuthorization;
    private final StockManagementService stockManagementService;
    private final AuditLogService auditLogService;

    public SaleReturnService(SaleReturnRepository saleReturnRepository,
                             SaleRepository saleRepository,
                             ProductRepository productRepository,
                             RoleAuthorization roleAuthorization,
                             StockManagementService stockManagementService,
                             AuditLogService auditLogService) {
        this.saleReturnRepository = saleReturnRepository;
        this.saleRepository = saleRepository;
        this.productRepository = productRepository;
        this.roleAuthorization = roleAuthorization;
        this.stockManagementService = stockManagementService;
        this.auditLogService = auditLogService;
    }

    public SaleReturnResponseDto createSaleReturn(SaleReturnDto dto) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasCreateSalePermission(userId)) {
            throw new SecurityException("User does not have permission to create sale return.");
        }

        if (dto.getReference() != null && saleReturnRepository.existsByReference(dto.getReference())) {
            throw new RuntimeException("Sale return reference already exists.");
        }

        Sale sale = saleRepository.findById(dto.getSaleId())
                .orElseThrow(() -> new RuntimeException("Sale not found with id " + dto.getSaleId()));

        if (sale.isDeleted()) {
            throw new RuntimeException("Cannot return a deleted sale.");
        }

        SaleReturn saleReturn = new SaleReturn();
        saleReturn.setReference(dto.getReference());
        saleReturn.setSale(sale);
        saleReturn.setReturnDate(dto.getReturnDate() != null ? dto.getReturnDate() : LocalDate.now());
        saleReturn.setReason(dto.getReason());

        saleReturn.setCreated_date(LocalDate.now());
        saleReturn.setCreated_time(LocalTime.now());
        saleReturn.setUpdated_date(LocalDate.now());
        saleReturn.setUpdated_time(LocalTime.now());
        saleReturn.setCreated_by_id(userId);

        if (dto.getItems() == null || dto.getItems().isEmpty()) {
            throw new RuntimeException("Sale return items are required.");
        }

        for (SaleReturnItemDto itemDto : dto.getItems()) {

            SaleItem saleItem = sale.getSaleItem()
                    .stream()
                    .filter(item -> item.getId().equals(itemDto.getSaleItemId()))
                    .findFirst()
                    .orElseThrow(() -> new RuntimeException(
                            "Sale item not found in this sale. SaleItem id: " + itemDto.getSaleItemId()
                    ));

            if (itemDto.getQuantity() <= 0) {
                throw new RuntimeException("Return quantity must be greater than 0.");
            }

            if (itemDto.getQuantity() > saleItem.getQuantity()) {
                throw new RuntimeException("Return quantity cannot be greater than sold quantity.");
            }

            Product product = saleItem.getProduct();

            SaleReturnItem returnItem = new SaleReturnItem();
            returnItem.setSaleReturn(saleReturn);
            returnItem.setSaleItem(saleItem);
            returnItem.setProduct(product);
            returnItem.setPrice(saleItem.getPrice());
            returnItem.setQuantity(itemDto.getQuantity());

            saleReturn.getSaleReturnItems().add(returnItem);
        }

        SaleReturn savedSaleReturn = saleReturnRepository.save(saleReturn);
        recordSaleReturnStockMovements(savedSaleReturn, "CREATE");

        Map<String, Object> state = new HashMap<>();
        state.put("reference", savedSaleReturn.getReference());
        state.put("saleReference", sale.getReference());
        auditLogService.logChange("SALE_RETURN", savedSaleReturn.getId(), "CREATE", null, state);

        return mapToResponseDto(savedSaleReturn);
    }

    public List<SaleReturnResponseDto> getAllSaleReturns() {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException("User does not have permission to view sale returns.");
        }

        List<SaleReturn> saleReturns = saleReturnRepository.findByDeletedFalseOrderByIdDesc();
        List<SaleReturnResponseDto> response = new ArrayList<>();

        for (SaleReturn saleReturn : saleReturns) {
            response.add(mapToResponseDto(saleReturn));
        }

        return response;
    }

    public SaleReturnResponseDto getSaleReturnById(Long id) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException("User does not have permission to view sale return.");
        }

        SaleReturn saleReturn = saleReturnRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Sale return not found with id " + id));

        return mapToResponseDto(saleReturn);
    }

    public SaleReturnResponseDto updateSaleReturn(Long id, SaleReturnUpdateDto dto) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasUpdateSalePermission(userId)) {
            throw new SecurityException("User does not have permission to update sale return.");
        }

        SaleReturn saleReturn = saleReturnRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Sale return not found with id " + id));

        if (saleReturn.isDeleted()) {
            throw new RuntimeException("Cannot update a deleted sale return.");
        }

        if (dto.getReference() != null && saleReturnRepository.existsByReferenceAndIdNot(
                dto.getReference(),
                id
        )) {
            throw new RuntimeException("Sale return reference already exists.");
        }

        Map<String, Object> oldState = new HashMap<>();
        oldState.put("reference", saleReturn.getReference());

        // Reverse old stock entries before updating
        reverseSaleReturnStockMovements(saleReturn, "UPDATE-REVERSE");

        if (dto.getReference() != null && !dto.getReference().trim().isEmpty()) {
            saleReturn.setReference(dto.getReference().trim());
        }

        if (dto.getReturnDate() != null) {
            saleReturn.setReturnDate(dto.getReturnDate());
        }

        if (dto.getReason() != null) {
            saleReturn.setReason(dto.getReason());
        }

        saleReturn.setUpdated_date(LocalDate.now());
        saleReturn.setUpdated_time(LocalTime.now());
        saleReturn.setUpdated_by_id(userId);

        if (dto.getItems() != null) {

            saleReturn.getSaleReturnItems().clear();

            if (dto.getItems().isEmpty()) {
                throw new RuntimeException("Sale return items cannot be empty.");
            }

            Sale sale = saleReturn.getSale();

            for (SaleReturnItemDto itemDto : dto.getItems()) {

                SaleItem saleItem = sale.getSaleItem()
                        .stream()
                        .filter(item -> item.getId().equals(itemDto.getSaleItemId()))
                        .findFirst()
                        .orElseThrow(() -> new RuntimeException(
                                "Sale item not found in this sale. SaleItem id: " + itemDto.getSaleItemId()
                        ));

                if (itemDto.getQuantity() <= 0) {
                    throw new RuntimeException("Return quantity must be greater than 0.");
                }

                if (itemDto.getQuantity() > saleItem.getQuantity()) {
                    throw new RuntimeException("Return quantity cannot be greater than sold quantity.");
                }

                Product product = saleItem.getProduct();

                SaleReturnItem returnItem = new SaleReturnItem();
                returnItem.setSaleReturn(saleReturn);
                returnItem.setSaleItem(saleItem);
                returnItem.setProduct(product);
                returnItem.setPrice(saleItem.getPrice());
                returnItem.setQuantity(itemDto.getQuantity());

                saleReturn.getSaleReturnItems().add(returnItem);
            }
        }

        SaleReturn savedSaleReturn = saleReturnRepository.save(saleReturn);
        recordSaleReturnStockMovements(savedSaleReturn, "UPDATE");

        Map<String, Object> newState = new HashMap<>();
        newState.put("reference", savedSaleReturn.getReference());
        auditLogService.logChange("SALE_RETURN", savedSaleReturn.getId(), "UPDATE", oldState, newState);

        return mapToResponseDto(savedSaleReturn);
    }

    public SaleReturn deleteSaleReturn(Long id) {

        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasDeleteSalePermission(userId)) {
            throw new SecurityException("User does not have permission to delete sale return.");
        }

        return saleReturnRepository.findById(id)
                .map(saleReturn -> {
                    if (!saleReturn.isDeleted()) {
                        reverseSaleReturnStockMovements(saleReturn, "DELETE");
                    }
                    Map<String, Object> oldState = new HashMap<>();
                    oldState.put("reference", saleReturn.getReference());

                    saleReturn.setDeleted(true);
                    saleReturn.setDeletedById(userId);
                    saleReturn.setDeletedDate(LocalDate.now());
                    saleReturn.setDeletedTime(LocalTime.now());

                    SaleReturn saved = saleReturnRepository.save(saleReturn);
                    auditLogService.logChange("SALE_RETURN", saved.getId(), "DELETE", oldState, null);
                    return saved;
                })
                .orElseThrow(() -> new RuntimeException("Sale return not found with id " + id));
    }

    private void recordSaleReturnStockMovements(SaleReturn saleReturn, String suffix) {
        Sale sale = saleReturn.getSale();
        if (sale == null || sale.getOutlet() == null) {
            return;
        }
        Long outletId = sale.getOutlet().getId();
        Long warehouseId = sale.getOutlet().getWarehouse() != null ? sale.getOutlet().getWarehouse().getId() : null;

        for (SaleReturnItem item : saleReturn.getSaleReturnItems()) {
            if (item.getProduct() != null) {
                StockMovementHelper.recordStockIn(
                        stockManagementService,
                        item.getProduct().getId(),
                        warehouseId,
                        outletId,
                        StockMovementHelper.toBigDecimal(item.getQuantity()),
                        StockTransactionType.SALE_RETURN,
                        saleReturn.getReference(),
                        "Sale Return",
                        suffix + "-" + item.getProduct().getId()
                );
            }
        }
    }

    private void reverseSaleReturnStockMovements(SaleReturn saleReturn, String suffix) {
        Sale sale = saleReturn.getSale();
        if (sale == null || sale.getOutlet() == null) {
            return;
        }
        Long outletId = sale.getOutlet().getId();
        Long warehouseId = sale.getOutlet().getWarehouse() != null ? sale.getOutlet().getWarehouse().getId() : null;

        for (SaleReturnItem item : saleReturn.getSaleReturnItems()) {
            if (item.getProduct() != null) {
                StockMovementHelper.reverseStockIn(
                        stockManagementService,
                        item.getProduct().getId(),
                        warehouseId,
                        outletId,
                        StockMovementHelper.toBigDecimal(item.getQuantity()),
                        StockTransactionType.SALE_RETURN,
                        saleReturn.getReference(),
                        "Sale Return Reversal",
                        suffix + "-" + item.getProduct().getId()
                );
            }
        }
    }

    private SaleReturnResponseDto mapToResponseDto(SaleReturn saleReturn) {

        SaleReturnResponseDto dto = new SaleReturnResponseDto();

        dto.setId(saleReturn.getId());
        dto.setReference(saleReturn.getReference());
        dto.setReturnDate(saleReturn.getReturnDate());
        dto.setReason(saleReturn.getReason());

        if (saleReturn.getSale() != null) {
            dto.setSaleId(saleReturn.getSale().getId());
            dto.setSaleReference(saleReturn.getSale().getReference());
        }

        List<SaleReturnItemResponseDto> itemDtos = new ArrayList<>();

        BigDecimal totalAmount = BigDecimal.ZERO;
        float totalQuantity = 0;

        if (saleReturn.getSaleReturnItems() != null) {
            for (SaleReturnItem item : saleReturn.getSaleReturnItems()) {

                SaleReturnItemResponseDto itemDto = new SaleReturnItemResponseDto();

                itemDto.setId(item.getId());

                if (item.getSaleItem() != null) {
                    itemDto.setSaleItemId(item.getSaleItem().getId());
                }

                if (item.getProduct() != null) {
                    itemDto.setProductId(item.getProduct().getId());
                    itemDto.setProductName(item.getProduct().getName());
                    itemDto.setProductCode(item.getProduct().getCode());
                }

                itemDto.setPrice(item.getPrice());
                itemDto.setQuantity(item.getQuantity());
                itemDto.setTotal(item.getPrice().multiply(BigDecimal.valueOf(item.getQuantity())));

                totalAmount = totalAmount.add(itemDto.getTotal());
                totalQuantity += itemDto.getQuantity();

                itemDtos.add(itemDto);
            }
        }

        dto.setItems(itemDtos);
        dto.setTotalReturnAmount(totalAmount);
        dto.setTotalReturnQuantity(totalQuantity);

        return dto;
    }
}