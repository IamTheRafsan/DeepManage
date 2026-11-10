package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.PurchaseDto;
import com.digitalrangersbd.DeepManage.Dto.PurchaseUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import com.digitalrangersbd.DeepManage.Util.CartDiscountCalculator;
import com.digitalrangersbd.DeepManage.Util.LineItemCalculator;
import com.digitalrangersbd.DeepManage.Util.PaymentStatusResolver;
import com.digitalrangersbd.DeepManage.Util.StockMovementHelper;

import lombok.extern.slf4j.Slf4j;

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
    private final ProductStockRepository productStockRepository;

    public PurchaseService(ProductRepository productRepository,
                           PurchaseRepository purchaseRepository,
                           RoleAuthorization roleAuthorization,
                           WarehouseRepository warehouseRepository,
                           UserRepository userRepository,
                           PaymentTypeRepository paymentTypeRepository,
                           StockManagementService stockManagementService,
                           AuditLogService auditLogService,
                           ProductStockRepository productStockRepository) {
        this.purchaseRepository = purchaseRepository;
        this.roleAuthorization = roleAuthorization;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.userRepository = userRepository;
        this.paymentTypeRepository = paymentTypeRepository;
        this.stockManagementService = stockManagementService;
        this.auditLogService = auditLogService;
        this.productStockRepository = productStockRepository;
    }

    public Purchase createPurchase(PurchaseDto dto) {
        String userId = UserContext.getUserId();

        if (!roleAuthorization.hasCreatePurchasePermission(userId)) {
            throw new SecurityException("User does not have the permission to create purchase");
        }

        if (dto.getWarehouse() == null) {
            throw new RuntimeException("Warehouse is required for stock addition.");
        }

        if (dto.getReference() != null && purchaseRepository.existsByReference(dto.getReference())) {
            throw new BusinessValidationException("Purchase reference '" + dto.getReference() + "' already exists. Please use a unique reference.");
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
            
            // Recalculate Product Cost Price using Weighted Average Costing (AVCO / WAC)
            updateWeightedAverageCost(product, item.getQuantity(), item.getPrice());

            item.setProduct(product);
            item.setPurchase(purchase);
            calculateItemTotal(item);
            purchase.getPurchaseItem().add(item);
        }

        BigDecimal itemsTotal = purchase.getPurchaseItem().stream().map(PurchaseItem::getItemTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal cartDiscount = CartDiscountCalculator.resolveDiscount(
                itemsTotal, dto.getTotalDiscountPercent(), dto.getTotalDiscountAmount());

        purchase.setTotalDiscountPercent(dto.getTotalDiscountPercent());
        purchase.setTotalDiscountAmount(cartDiscount);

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

    /**
     * Weighted Average Costing (AVCO / WAC) formula:
     * New Cost = ((Current Stock * Current Cost) + (New Purchase Qty * New Unit Price)) / (Current Stock + New Purchase Qty)
     */
    private void updateWeightedAverageCost(Product product, float newQty, BigDecimal newUnitPrice) {
        if (newUnitPrice == null || newUnitPrice.compareTo(BigDecimal.ZERO) <= 0) {
            return;
        }

        Float currentStockFloat = productStockRepository.findAllByProductId(product.getId())
                .stream()
                .map(ps -> ps.getCurrentStock() != null ? ps.getCurrentStock().floatValue() : 0f)
                .reduce(0f, Float::sum);
        double currentStock = (currentStockFloat > 0) ? currentStockFloat : 0.0;
        BigDecimal currentCost = product.getCostPrice();

        if (currentStock <= 0 || currentCost == null || currentCost.compareTo(BigDecimal.ZERO) <= 0) {
            product.setCostPrice(newUnitPrice);
        } else {
            BigDecimal currentTotalValue = currentCost.multiply(BigDecimal.valueOf(currentStock));
            BigDecimal newPurchaseValue = newUnitPrice.multiply(BigDecimal.valueOf(newQty));
            double totalStock = currentStock + newQty;

            BigDecimal newAverageCost = currentTotalValue.add(newPurchaseValue)
                    .divide(BigDecimal.valueOf(totalStock), 2, RoundingMode.HALF_UP);

            product.setCostPrice(newAverageCost);
        }
        productRepository.save(product);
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
        throw new BusinessValidationException(
            "Editing completed purchases is disabled to maintain Weighted Average Costing and stock integrity. " +
            "Please use Purchase Return, Weight Loss, Weight Wastage, or Stock Adjustment instead."
        );
    }

    public Purchase deletePurchase(Long id) {
        throw new BusinessValidationException(
            "Deleting purchases is disabled to maintain Weighted Average Costing and stock integrity. " +
            "Please use Purchase Return, Weight Loss, Weight Wastage, or Stock Adjustment instead."
        );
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
                    suffix + "-" + purchase.getId() + "-" + item.getProduct().getId()
            );
        }
    }
}
