package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.StockLedgerResponseDto;
import com.digitalrangersbd.DeepManage.Entity.StockLedger;
import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.Exception.InvalidStockOperationException;
import com.digitalrangersbd.DeepManage.Repository.StockLedgerRepository;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;

@Service
@Transactional(readOnly = true)
public class StockLedgerService {

    private final StockLedgerRepository stockLedgerRepository;
    private final RoleAuthorization roleAuthorization;

    @Autowired
    public StockLedgerService(StockLedgerRepository stockLedgerRepository, RoleAuthorization roleAuthorization) {
        this.stockLedgerRepository = stockLedgerRepository;
        this.roleAuthorization = roleAuthorization;
    }

    public Page<StockLedgerResponseDto> getLedger(Long productId, Long warehouseId, Long outletId, String transactionTypeStr, LocalDate fromDate, LocalDate toDate, String sourceReference, Pageable pageable) {
        String userId = UserContext.getUserId();
        roleAuthorization.requirePermission(userId, Permission.VIEW_STOCK_REPORT);

        StockTransactionType transactionType = null;
        if (transactionTypeStr != null && !transactionTypeStr.isEmpty()) {
            try {
                transactionType = StockTransactionType.valueOf(transactionTypeStr);
            } catch (IllegalArgumentException e) {
                throw new InvalidStockOperationException("Unknown transaction type");
            }
        }

        Page<StockLedger> ledgerPage = stockLedgerRepository.findFiltered(
                productId,
                warehouseId,
                outletId,
                transactionType,
                fromDate,
                toDate,
                sourceReference,
                pageable
        );

        return ledgerPage.map(this::mapToDto);
    }

    public StockLedgerResponseDto getLedgerById(Long id) {
        String userId = UserContext.getUserId();
        roleAuthorization.requirePermission(userId, Permission.VIEW_STOCK_REPORT);

        StockLedger ledger = stockLedgerRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Stock Ledger entry not found"));

        return mapToDto(ledger);
    }

    private StockLedgerResponseDto mapToDto(StockLedger sl) {
        StockLedgerResponseDto dto = new StockLedgerResponseDto();
        dto.setId(sl.getId());
        dto.setReference(sl.getReference());
        
        if (sl.getProduct() != null) {
            dto.setProductId(sl.getProduct().getId());
            dto.setProductName(sl.getProduct().getName());
            dto.setProductCode(sl.getProduct().getCode());
        }
        
        if (sl.getWarehouse() != null) {
            dto.setWarehouseId(sl.getWarehouse().getId());
            dto.setWarehouseName(sl.getWarehouse().getName());
        }
        
        if (sl.getOutlet() != null) {
            dto.setOutletId(sl.getOutlet().getId());
            dto.setOutletName(sl.getOutlet().getName());
        }
        
        dto.setTransactionType(sl.getTransactionType() != null ? sl.getTransactionType().name() : null);
        dto.setQuantityIn(sl.getQuantityIn());
        dto.setQuantityOut(sl.getQuantityOut());
        dto.setBalanceAfter(sl.getBalanceAfter());
        dto.setSourceReference(sl.getSourceReference());
        dto.setReason(sl.getReason());
        dto.setTransactionDate(sl.getTransactionDate());
        dto.setTransactionTime(sl.getTransactionTime());
        
        return dto;
    }
}
