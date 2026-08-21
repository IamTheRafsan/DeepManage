// service/StockManagementService.java
package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Dto.StockMovementRequest;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.Exception.*;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.dao.OptimisticLockingFailureException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

@Slf4j
@Service
@RequiredArgsConstructor
@Transactional
public class StockManagementService {

    private final StockLedgerRepository stockLedgerRepository;
    private final ProductStockRepository productStockRepository;
    private final IdempotencyRepository idempotencyRepository;
    private final AuditLogService auditLogService;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final OutletRepository outletRepository;

    @Transactional(rollbackFor = Exception.class)
    public StockLedger recordStockMovement(StockMovementRequest request) {
        // 1. Idempotency check
        if (idempotencyRepository.existsByIdempotencyKey(request.getIdempotencyKey())) {
            throw new DuplicateTransactionException("Transaction already processed: " + request.getIdempotencyKey());
        }

        // 2. Validation
        validateStockMovement(request);

        // 3. Get or create ProductStock
        ProductStock productStock = getOrCreateProductStock(request);

        // 4. Calculate new balance
        BigDecimal quantityIn = request.getQuantityIn() != null ? request.getQuantityIn() : BigDecimal.ZERO;
        BigDecimal quantityOut = request.getQuantityOut() != null ? request.getQuantityOut() : BigDecimal.ZERO;
        BigDecimal newBalance = productStock.getCurrentStock().add(quantityIn).subtract(quantityOut);

        // 5. Validate negative stock
        if (newBalance.compareTo(BigDecimal.ZERO) < 0 && !request.isAllowNegative()) {
            throw new InsufficientStockException(
                    String.format("Insufficient stock for product %d. Available: %s, Required: %s",
                            request.getProductId(),
                            productStock.getCurrentStock(),
                            quantityOut
                    )
            );
        }

        // 6. Create and save ledger entry
        StockLedger ledger = createLedgerEntry(request, newBalance);
        StockLedger savedLedger = stockLedgerRepository.save(ledger);

        // 7. Update stock with retry
        updateStockWithRetry(productStock, newBalance);

        // 8. Save idempotency record
        saveIdempotencyRecord(request);

        // 9. Audit log
        auditLogService.logStockChange(request, productStock, newBalance);

        return savedLedger;
    }

    private ProductStock getOrCreateProductStock(StockMovementRequest request) {
        List<ProductStock> stocks = productStockRepository
                .findByProductAndWarehouseAndOutletForUpdate(
                        request.getProductId(),
                        request.getWarehouseId(),
                        request.getOutletId()
                );
        if (!stocks.isEmpty()) {
            ProductStock found = stocks.get(0);
            // If checking outlet stock and it has insufficient stock for deduction, fallback to parent warehouse stock if available
            BigDecimal qtyOut = request.getQuantityOut() != null ? request.getQuantityOut() : BigDecimal.ZERO;
            if (request.getOutletId() != null && qtyOut.compareTo(BigDecimal.ZERO) > 0 && found.getCurrentStock().compareTo(qtyOut) < 0) {
                if (request.getWarehouseId() != null) {
                    List<ProductStock> warehouseStocks = productStockRepository
                            .findByProductAndWarehouseAndOutletForUpdate(
                                    request.getProductId(),
                                    request.getWarehouseId(),
                                    null
                            );
                    if (!warehouseStocks.isEmpty() && warehouseStocks.get(0).getCurrentStock().compareTo(qtyOut) >= 0) {
                        return warehouseStocks.get(0);
                    }
                }
            }
            return found;
        }

        // If no outlet stock entry exists, check parent warehouse stock
        if (request.getOutletId() != null && request.getWarehouseId() != null) {
            List<ProductStock> warehouseStocks = productStockRepository
                    .findByProductAndWarehouseAndOutletForUpdate(
                            request.getProductId(),
                            request.getWarehouseId(),
                            null
                    );
            if (!warehouseStocks.isEmpty()) {
                return warehouseStocks.get(0);
            }
        }

        return createProductStock(request);
    }

    private ProductStock createProductStock(StockMovementRequest request) {
        Product product = productRepository.findById(request.getProductId())
                .orElseThrow(() -> new RuntimeException("Product not found: " + request.getProductId()));

        ProductStock productStock = new ProductStock();
        productStock.setProduct(product);

        if (request.getWarehouseId() != null) {
            Warehouse warehouse = warehouseRepository.findById(request.getWarehouseId())
                    .orElseThrow(() -> new RuntimeException("Warehouse not found: " + request.getWarehouseId()));
            productStock.setWarehouse(warehouse);
        }

        if (request.getOutletId() != null) {
            Outlet outlet = outletRepository.findById(request.getOutletId())
                    .orElseThrow(() -> new RuntimeException("Outlet not found: " + request.getOutletId()));
            productStock.setOutlet(outlet);
        }

        productStock.setCurrentStock(BigDecimal.ZERO);
        return productStockRepository.save(productStock);
    }

    private void updateStockWithRetry(ProductStock productStock, BigDecimal newBalance) {
        int maxRetries = 3;
        int attempt = 0;

        while (attempt < maxRetries) {
            try {
                productStock.setCurrentStock(newBalance);
                productStock.setLastUpdatedDate(LocalDate.now());
                productStock.setLastUpdatedTime(LocalTime.now());
                productStock.setLastUpdatedBy(UserContext.getUserId());
                productStockRepository.save(productStock);

                // Synchronize overall product stock on Product entity
                Product p = productStock.getProduct();
                if (p != null) {
                    BigDecimal totalStock = stockLedgerRepository.calculateBalanceForLocation(p.getId(), null, null);
                    p.setStock(totalStock.floatValue());
                    productRepository.save(p);
                }
                return;
            } catch (OptimisticLockingFailureException e) {
                attempt++;
                if (attempt >= maxRetries) {
                    throw new ConcurrentStockUpdateException(
                            "Failed to update stock after " + maxRetries + " attempts. Please retry."
                    );
                }
                // Refresh product stock
                productStock = productStockRepository.findById(productStock.getId())
                        .orElseThrow(() -> new RuntimeException("Product stock not found"));
                try {
                    Thread.sleep(100);
                } catch (InterruptedException ie) {
                    Thread.currentThread().interrupt();
                    throw new RuntimeException("Retry interrupted", ie);
                }
            }
        }
    }

    private void validateStockMovement(StockMovementRequest request) {
        BigDecimal quantityIn = request.getQuantityIn() != null ? request.getQuantityIn() : BigDecimal.ZERO;
        BigDecimal quantityOut = request.getQuantityOut() != null ? request.getQuantityOut() : BigDecimal.ZERO;

        if (quantityIn.compareTo(BigDecimal.ZERO) < 0 || quantityOut.compareTo(BigDecimal.ZERO) < 0) {
            throw new InvalidStockOperationException("Quantities cannot be negative");
        }

        if (quantityIn.compareTo(BigDecimal.ZERO) == 0 && quantityOut.compareTo(BigDecimal.ZERO) == 0) {
            throw new InvalidStockOperationException("Both quantity in and out cannot be zero");
        }

        if (request.getProductId() == null) {
            throw new InvalidStockOperationException("Product ID is required");
        }
    }

    private StockLedger createLedgerEntry(StockMovementRequest request, BigDecimal newBalance) {
        Product product = productRepository.getReferenceById(request.getProductId());

        StockLedger ledger = new StockLedger();
        ledger.setReference(generateReference(request.getTransactionType()));
        ledger.setProduct(product);

        if (request.getWarehouseId() != null) {
            Warehouse warehouse = warehouseRepository.getReferenceById(request.getWarehouseId());
            ledger.setWarehouse(warehouse);
        }

        if (request.getOutletId() != null) {
            Outlet outlet = outletRepository.getReferenceById(request.getOutletId());
            ledger.setOutlet(outlet);
        }

        ledger.setTransactionType(request.getTransactionType());
        ledger.setQuantityIn(request.getQuantityIn() != null ? request.getQuantityIn() : BigDecimal.ZERO);
        ledger.setQuantityOut(request.getQuantityOut() != null ? request.getQuantityOut() : BigDecimal.ZERO);
        ledger.setBalanceAfter(newBalance);
        ledger.setSourceReference(request.getSourceReference());
        ledger.setReason(request.getReason());
        ledger.setTransactionDate(LocalDate.now());
        ledger.setTransactionTime(LocalTime.now());
        ledger.setCreated_date(LocalDate.now());
        ledger.setCreated_time(LocalTime.now());
        ledger.setCreated_by_id(UserContext.getUserId());
        return ledger;
    }

    private void saveIdempotencyRecord(StockMovementRequest request) {
        IdempotencyRecord record = new IdempotencyRecord();
        record.setIdempotencyKey(request.getIdempotencyKey());
        record.setTransactionType(request.getTransactionType().name());
        record.setReference(request.getSourceReference());
        record.setProcessedDate(LocalDate.now());
        record.setProcessedTime(LocalTime.now());
        record.setProcessedBy(UserContext.getUserId());
        record.setCreated_date(LocalDate.now());
        record.setCreated_time(LocalTime.now());
        idempotencyRepository.save(record);
    }

    private String generateReference(StockTransactionType type) {
        return type.name() + "-" + System.currentTimeMillis() + "-" + UUID.randomUUID().toString().substring(0, 8);
    }
}