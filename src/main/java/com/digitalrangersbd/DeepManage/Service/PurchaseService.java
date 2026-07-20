package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.PurchaseDto;
import com.digitalrangersbd.DeepManage.Dto.PurchaseUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import com.digitalrangersbd.DeepManage.Util.CartDiscountCalculator;
import com.digitalrangersbd.DeepManage.Util.LineItemCalculator;
import com.digitalrangersbd.DeepManage.Util.PaymentStatusResolver;
import com.digitalrangersbd.DeepManage.Util.StockMovementHelper;
import org.springframework.stereotype.Service;
import lombok.extern.slf4j.Slf4j;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;

@Slf4j
@Service
@Transactional
public class PurchaseService {

    private final PurchaseRepository purchaseRepository;
    private final RoleAuthorization roleAuthorization;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final UserRepository userRepository;
    private final PaymentTypeRepository paymentTypeRepository;
    private final StockManagementService stockManagementService;
    private final AuditLogService auditLogService;

    public PurchaseService(ProductRepository productRepository,
                           PurchaseRepository purchaseRepository,
                           RoleAuthorization roleAuthorization,
                           WarehouseRepository warehouseRepository,
                           UserRepository userRepository,
                           PaymentTypeRepository paymentTypeRepository,
                           StockManagementService stockManagementService,
                           AuditLogService auditLogService) {
        this.purchaseRepository = purchaseRepository;
        this.roleAuthorization = roleAuthorization;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.userRepository = userRepository;
        this.paymentTypeRepository = paymentTypeRepository;
        this.stockManagementService = stockManagementService;
        this.auditLogService = auditLogService;
    }

    public Purchase createPurchase(PurchaseDto dto) {
        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasCreatePurchasePermission(userId)) {
            throw new SecurityException("User does not have the permission to create purchase");
        }

        if (dto.getWarehouse() == null) {
            throw new RuntimeException("Warehouse is required for stock addition.");
        }

        Purchase purchase = new Purchase();
        purchase.setReference(dto.getReference());
        purchase.setPurchaseDate(dto.getPurchaseDate());

        if (dto.getSupplier() != null) {
            User supplier = userRepository.findById(dto.getSupplier())
                    .orElseThrow(() -> new RuntimeException("Supplier not found"));
            purchase.setSupplier(supplier);
        }

        if (dto.getPurchasedBy() != null) {
            User purchasedBy = userRepository.findById(dto.getPurchasedBy())
                    .orElseThrow(() -> new RuntimeException("Purchased By id not found"));
            purchase.setPurchasedBy(purchasedBy);
        }

        Warehouse warehouse = warehouseRepository.findById(dto.getWarehouse())
                .orElseThrow(() -> new RuntimeException("Warehouse not found"));
        purchase.setWarehouse(warehouse);

        if (dto.getPaymentType() != null) {
            PaymentType paymentType = paymentTypeRepository.findById(dto.getPaymentType())
                    .orElseThrow(() -> new RuntimeException("Payment type not found"));
            purchase.setPaymentType(paymentType);
        }

        purchase.setCreated_date(LocalDate.now());
        purchase.setCreated_time(LocalTime.now());
        purchase.setUpdated_date(LocalDate.now());
        purchase.setUpdated_time(LocalTime.now());
        purchase.setCreated_by_id(userId);

        List<PurchaseItem> purchaseItems = dto.getPurchaseItem();
        if (purchaseItems == null || purchaseItems.isEmpty()) {
            throw new RuntimeException("Purchase items are required.");
        }

        for (PurchaseItem item : purchaseItems) {
            if (item.getProduct() == null || item.getProduct().getId() == null) {
                throw new RuntimeException("Product is required for each purchase item.");
            }
            Product product = productRepository.findById(item.getProduct().getId())
                    .orElseThrow(() -> new RuntimeException("Product not found"));
            item.setProduct(product);
            item.setPurchase(purchase);
            calculateItemTotal(item);
            purchase.getPurchaseItem().add(item);
        }

        BigDecimal itemsTotal = purchase.getPurchaseItem().stream().map(PurchaseItem::getItemTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal cartDiscount = CartDiscountCalculator.resolveDiscount(
                itemsTotal, dto.getTotalDiscountPercent(), dto.getTotalDiscountAmount());

        purchase.setTotalDiscountPercent(dto.getTotalDiscountPercent());
        purchase.setTotalDiscountAmount(dto.getTotalDiscountAmount());

        BigDecimal totalAmount = itemsTotal.subtract(cartDiscount);
        purchase.setTotalAmount(totalAmount);

        BigDecimal paidAmount = dto.getPaidAmount() != null ? dto.getPaidAmount() : totalAmount;
        purchase.setPaidAmount(paidAmount);
        purchase.setPaymentStatus(PaymentStatusResolver.resolve(totalAmount, paidAmount, dto.getPaymentStatus()));

        Purchase savedPurchase = purchaseRepository.save(purchase);
        recordPurchaseStockMovements(savedPurchase, "CREATE");

        Map<String, Object> state = new HashMap<>();
        state.put("reference", savedPurchase.getReference());
        state.put("totalAmount", savedPurchase.getTotalAmount());
        auditLogService.logChange("PURCHASE", savedPurchase.getId(), "CREATE", null, state);

        return savedPurchase;
    }

    public Page<Purchase> getAllPurchase(Pageable pageable) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewPurchasePermission(userId)) {
            throw new SecurityException("User does not have the permission to view purchase");
        }
        return purchaseRepository.findByDeletedFalse(pageable);
    }

    public Optional<Purchase> getPurchaseById(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewPurchasePermission(userId)) {
            throw new SecurityException("User does not have the permission to view purchase");
        }
        return purchaseRepository.findById(id);
    }

    public Purchase updatePurchase(Long id, PurchaseUpdateDto dto) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasUpdatePurchasePermission(userId)) {
            throw new SecurityException("User does not have the permission to update purchase");
        }

        Purchase purchase = purchaseRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Purchase id not found" + id));

        if (purchase.isDeleted()) {
            throw new RuntimeException("Cannot update a deleted purchase.");
        }

        Map<String, Object> oldState = new HashMap<>();
        oldState.put("reference", purchase.getReference());
        oldState.put("totalAmount", purchase.getTotalAmount());

        reversePurchaseStockMovements(purchase, "UPDATE-REVERSE");

        if (dto.getReference() != null) purchase.setReference(dto.getReference());
        if (dto.getPurchaseDate() != null) purchase.setPurchaseDate(dto.getPurchaseDate());
        purchase.setUpdated_date(LocalDate.now());
        purchase.setUpdated_time(LocalTime.now());
        purchase.setUpdated_by_id(userId);

        if (dto.getSupplier() != null) {
            User supplier = userRepository.findById(dto.getSupplier())
                    .orElseThrow(() -> new RuntimeException("Supplier not found"));
            purchase.setSupplier(supplier);
        }

        if (dto.getPurchasedBy() != null) {
            User purchasedBy = userRepository.findById(dto.getPurchasedBy())
                    .orElseThrow(() -> new RuntimeException("Purchased By id not found"));
            purchase.setPurchasedBy(purchasedBy);
        }

        if (dto.getWarehouse() != null) {
            Warehouse warehouse = warehouseRepository.findById(dto.getWarehouse())
                    .orElseThrow(() -> new RuntimeException("Warehouse not found"));
            purchase.setWarehouse(warehouse);
        }

        if (dto.getPaymentType() != null) {
            PaymentType paymentType = paymentTypeRepository.findById(dto.getPaymentType())
                    .orElseThrow(() -> new RuntimeException("Payment type not found"));
            purchase.setPaymentType(paymentType);
        }

        if (dto.getPurchaseItem() != null) {
            purchase.getPurchaseItem().clear();
            for (PurchaseItem item : dto.getPurchaseItem()) {
                Product product = productRepository.findById(item.getProduct().getId())
                        .orElseThrow(() -> new RuntimeException("Product with ID " + item.getProduct().getId() + " not found."));
                item.setPurchase(purchase);
                item.setProduct(product);
                calculateItemTotal(item);
                purchase.getPurchaseItem().add(item);
            }
        }

        BigDecimal itemsTotal = purchase.getPurchaseItem().stream().map(PurchaseItem::getItemTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal cartDiscount = CartDiscountCalculator.resolveDiscount(
                itemsTotal, dto.getTotalDiscountPercent(), dto.getTotalDiscountAmount());

        purchase.setTotalDiscountPercent(dto.getTotalDiscountPercent());
        purchase.setTotalDiscountAmount(dto.getTotalDiscountAmount());

        BigDecimal totalAmount = itemsTotal.subtract(cartDiscount);
        purchase.setTotalAmount(totalAmount);

        if (dto.getPaidAmount() != null) {
            purchase.setPaidAmount(dto.getPaidAmount());
        }
        purchase.setPaymentStatus(PaymentStatusResolver.resolve(
                totalAmount, purchase.getPaidAmount(), dto.getPaymentStatus() != null ? dto.getPaymentStatus() : purchase.getPaymentStatus()
        ));

        Purchase savedPurchase = purchaseRepository.save(purchase);
        recordPurchaseStockMovements(savedPurchase, "UPDATE");

        Map<String, Object> newState = new HashMap<>();
        newState.put("reference", savedPurchase.getReference());
        newState.put("totalAmount", savedPurchase.getTotalAmount());
        auditLogService.logChange("PURCHASE", savedPurchase.getId(), "UPDATE", oldState, newState);

        return savedPurchase;
    }

    public Purchase deletePurchase(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasDeletePurchasePermission(userId)) {
            throw new SecurityException("User does not have the permission to delete purchase");
        }

        return purchaseRepository.findById(id)
                .map(purchase -> {
                    if (!purchase.isDeleted()) {
                        reversePurchaseStockMovements(purchase, "DELETE");
                    }
                    Map<String, Object> oldState = new HashMap<>();
                    oldState.put("reference", purchase.getReference());
                    oldState.put("totalAmount", purchase.getTotalAmount());
                    
                    purchase.setDeleted(true);
                    purchase.setDeletedById(userId);
                    purchase.setDeletedDate(LocalDate.now());
                    purchase.setDeletedTime(LocalTime.now());
                    
                    Purchase savedPurchase = purchaseRepository.save(purchase);
                    auditLogService.logChange("PURCHASE", savedPurchase.getId(), "DELETE", oldState, null);
                    return savedPurchase;
                })
                .orElseThrow(() -> new RuntimeException("Purchase not found with id " + id));
    }

    private void calculateItemTotal(PurchaseItem item) {
        BigDecimal itemTotal = LineItemCalculator.calculateItemTotal(
                item.getPrice(), item.getQuantity(),
                item.getDiscountPercent(), item.getDiscountAmount(),
                item.getTaxPercent(), item.getTaxAmount()
        );
        item.setItemTotal(itemTotal);
    }

    private void recordPurchaseStockMovements(Purchase purchase, String suffix) {
        if (purchase.getWarehouse() == null) {
            throw new RuntimeException("Warehouse is required for stock addition.");
        }
        Long warehouseId = purchase.getWarehouse().getId();
        for (PurchaseItem item : purchase.getPurchaseItem()) {
            StockMovementHelper.recordStockIn(
                    stockManagementService,
                    item.getProduct().getId(),
                    warehouseId,
                    null,
                    StockMovementHelper.toBigDecimal(item.getQuantity()),
                    StockTransactionType.PURCHASE,
                    purchase.getReference(),
                    "Purchase",
                    suffix + "-" + item.getProduct().getId()
            );
        }
    }

    private void reversePurchaseStockMovements(Purchase purchase, String suffix) {
        if (purchase.getWarehouse() == null) {
            return;
        }
        Long warehouseId = purchase.getWarehouse().getId();
        for (PurchaseItem item : purchase.getPurchaseItem()) {
            StockMovementHelper.reverseStockIn(
                    stockManagementService,
                    item.getProduct().getId(),
                    warehouseId,
                    null,
                    StockMovementHelper.toBigDecimal(item.getQuantity()),
                    StockTransactionType.PURCHASE,
                    purchase.getReference(),
                    "Purchase reversal",
                    suffix + "-" + item.getProduct().getId()
            );
        }
    }
}
