package com.digitalrangersbd.DeepManage.Service;

import java.math.BigDecimal;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.SaleDto;
import com.digitalrangersbd.DeepManage.Dto.SaleUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.PaymentStatus;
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
public class SaleService {

    private final SaleRepository saleRepository;
    private final RoleAuthorization roleAuthorization;
    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final OutletRepository outletRepository;
    private final PaymentTypeRepository paymentTypeRepository;
    private final StockManagementService stockManagementService;
    private final AuditLogService auditLogService;
    private final CouponRepository couponRepository;
    private final CouponService couponService;

    public SaleService(SaleRepository saleRepository,
                       RoleAuthorization roleAuthorization,
                       ProductRepository productRepository,
                       UserRepository userRepository,
                       OutletRepository outletRepository,
                       PaymentTypeRepository paymentTypeRepository,
                       StockManagementService stockManagementService,
                       AuditLogService auditLogService,
                       CouponRepository couponRepository,
                       CouponService couponService) {
        this.saleRepository = saleRepository;
        this.roleAuthorization = roleAuthorization;
        this.productRepository = productRepository;
        this.userRepository = userRepository;
        this.outletRepository = outletRepository;
        this.paymentTypeRepository = paymentTypeRepository;
        this.stockManagementService = stockManagementService;
        this.auditLogService = auditLogService;
        this.couponRepository = couponRepository;
        this.couponService = couponService;
    }

    public Sale createSale(SaleDto dto) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasCreateSalePermission(userId)) {
            throw new SecurityException("User does not have permission to create sale.");
        }

        if (dto.getOutlet() == null) {
            throw new RuntimeException("Outlet is required for stock deduction.");
        }

        Sale sale = new Sale();
        sale.setReference(dto.getReference());
        sale.setSaleDate(dto.getSaleDate());
        sale.setCreated_date(LocalDate.now());
        sale.setCreated_time(LocalTime.now());
        sale.setUpdated_date(LocalDate.now());
        sale.setUpdated_time(LocalTime.now());
        sale.setCreated_by_id(userId);

        if (dto.getCustomer() != null && !dto.getCustomer().trim().isEmpty()) {
            User customer = userRepository.findById(dto.getCustomer())
                    .orElseThrow(() -> new RuntimeException("Customer user not found: " + dto.getCustomer()));
            sale.setCustomer(customer);
        }

        if (dto.getSoldBy() != null) {
            User soldBy = userRepository.findById(dto.getSoldBy())
                    .orElseThrow(() -> new RuntimeException("User not found"));
            sale.setSoldBy(soldBy);
        }

        Outlet outlet = outletRepository.findById(dto.getOutlet())
                .orElseThrow(() -> new RuntimeException("Outlet not found"));
        sale.setOutlet(outlet);

        if (dto.getPaymentType() != null) {
            PaymentType paymentType = paymentTypeRepository.findById(dto.getPaymentType())
                    .orElseThrow(() -> new RuntimeException("Payment type not found"));
            sale.setPaymentType(paymentType);
        }

        List<SaleItem> saleItems = dto.getSaleItem();
        if (saleItems == null || saleItems.isEmpty()) {
            throw new RuntimeException("Sale items are required.");
        }

        for (SaleItem item : saleItems) {
            if (item.getProduct() == null || item.getProduct().getId() == null) {
                throw new RuntimeException("Product is required for each sale item.");
            }
            Product product = productRepository.findById(item.getProduct().getId())
                    .orElseThrow(() -> new RuntimeException("Product not found"));
            item.setProduct(product);
            item.setCostPriceAtSale(product.getCostPrice());
            item.setSale(sale);
            calculateItemTotal(item);
            sale.getSaleItem().add(item);
        }

        BigDecimal itemsTotal = sale.getSaleItem().stream().map(SaleItem::getItemTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal cartDiscount = CartDiscountCalculator.resolveDiscount(
                itemsTotal, dto.getTotalDiscountPercent(), dto.getTotalDiscountAmount());

        sale.setTotalDiscountPercent(dto.getTotalDiscountPercent());
        sale.setTotalDiscountAmount(dto.getTotalDiscountAmount());

        if (dto.getCouponId() != null) {
            Coupon coupon = couponRepository.findById(dto.getCouponId())
                    .orElseThrow(() -> new IllegalArgumentException("Coupon not found with ID " + dto.getCouponId()));
            couponService.validateCoupon(coupon.getCode());
            coupon.setCurrentUses(coupon.getCurrentUses() != null ? coupon.getCurrentUses() + 1 : 1);
            couponRepository.save(coupon);
            sale.setCoupon(coupon);
        }

        BigDecimal totalAmount = itemsTotal.subtract(cartDiscount);
        sale.setTotalAmount(totalAmount);

        BigDecimal paidAmount = dto.getPaidAmount() != null ? dto.getPaidAmount() : totalAmount;
        sale.setPaidAmount(paidAmount);
        sale.setPaymentStatus(PaymentStatusResolver.resolve(totalAmount, paidAmount, dto.getPaymentStatus()));

        Sale savedSale = saleRepository.save(sale);
        recordSaleStockMovements(savedSale, "CREATE");

        Map<String, Object> state = new HashMap<>();
        state.put("reference", savedSale.getReference());
        state.put("totalAmount", savedSale.getTotalAmount());
        auditLogService.logChange("SALE", savedSale.getId(), "CREATE", null, state);

        return savedSale;
    }

    public Page<Sale> getAllSale(Pageable pageable) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException("User does not have the permission to view sale");
        }
        return saleRepository.findByDeletedFalse(pageable);
    }

    public List<Sale> getDueSales() {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException("User does not have the permission to view sale");
        }
        return saleRepository.findByDeletedFalseAndPaymentStatusNot(PaymentStatus.PAID);
    }

    public Optional<Sale> getSaleById(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasViewSalePermission(userId)) {
            throw new SecurityException("User does not have the permission to view sale.");
        }
        return saleRepository.findById(id);
    }

    public Sale updateSale(Long id, SaleUpdateDto dto) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasUpdateSalePermission(userId)) {
            throw new SecurityException("User does not have the permission to update sale");
        }

        Sale sale = saleRepository.findById(id)
                .orElseThrow(() -> new RuntimeException("Sale id not found" + id));

        if (sale.isDeleted()) {
            throw new RuntimeException("Cannot update a deleted sale.");
        }

        Map<String, Object> oldState = new HashMap<>();
        oldState.put("reference", sale.getReference());
        oldState.put("totalAmount", sale.getTotalAmount());

        reverseSaleStockMovements(sale, "UPDATE-REVERSE");

        if (dto.getReference() != null) sale.setReference(dto.getReference());
        if (dto.getSaleDate() != null) sale.setSaleDate(dto.getSaleDate());
        sale.setUpdated_date(LocalDate.now());
        sale.setUpdated_time(LocalTime.now());
        sale.setUpdated_by_id(userId);

        if (dto.getCustomer() != null) {
            User customer = userRepository.findById(dto.getCustomer())
                    .orElseThrow(() -> new RuntimeException("User not found"));
            sale.setCustomer(customer);
        }

        if (dto.getSoldBy() != null) {
            User soldBy = userRepository.findById(dto.getSoldBy())
                    .orElseThrow(() -> new RuntimeException("User not found"));
            sale.setSoldBy(soldBy);
        }

        if (dto.getOutlet() != null) {
            Outlet outlet = outletRepository.findById(dto.getOutlet())
                    .orElseThrow(() -> new RuntimeException("Outlet not found"));
            sale.setOutlet(outlet);
        }

        if (dto.getPaymentType() != null) {
            PaymentType paymentType = paymentTypeRepository.findById(dto.getPaymentType())
                    .orElseThrow(() -> new RuntimeException("Payment type not found"));
            sale.setPaymentType(paymentType);
        }

        if (dto.getSaleItem() != null) {
            sale.getSaleItem().clear();
            for (SaleItem item : dto.getSaleItem()) {
                Product product = productRepository.findById(item.getProduct().getId())
                        .orElseThrow(() -> new RuntimeException("Product with ID " + item.getProduct().getId() + " not found."));
                item.setSale(sale);
                item.setProduct(product);
                item.setCostPriceAtSale(item.getCostPriceAtSale() != null ? item.getCostPriceAtSale() : product.getCostPrice());
                calculateItemTotal(item);
                sale.getSaleItem().add(item);
            }
        }

        BigDecimal itemsTotal = sale.getSaleItem().stream().map(SaleItem::getItemTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

        BigDecimal cartDiscount = CartDiscountCalculator.resolveDiscount(
                itemsTotal, dto.getTotalDiscountPercent(), dto.getTotalDiscountAmount());

        sale.setTotalDiscountPercent(dto.getTotalDiscountPercent());
        sale.setTotalDiscountAmount(dto.getTotalDiscountAmount());

        BigDecimal totalAmount = itemsTotal.subtract(cartDiscount);
        sale.setTotalAmount(totalAmount);

        if (dto.getPaidAmount() != null) {
            sale.setPaidAmount(dto.getPaidAmount());
        }
        sale.setPaymentStatus(PaymentStatusResolver.resolve(
                totalAmount, sale.getPaidAmount(), dto.getPaymentStatus() != null ? dto.getPaymentStatus() : sale.getPaymentStatus()
        ));

        Sale savedSale = saleRepository.save(sale);
        recordSaleStockMovements(savedSale, "UPDATE");

        Map<String, Object> newState = new HashMap<>();
        newState.put("reference", savedSale.getReference());
        newState.put("totalAmount", savedSale.getTotalAmount());
        auditLogService.logChange("SALE", savedSale.getId(), "UPDATE", oldState, newState);

        return savedSale;
    }

    public Sale deleteSale(Long id) {
        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasDeleteSalePermission(userId)) {
            throw new SecurityException("User do not have the permission to delete Sale");
        }

        return saleRepository.findById(id)
                .map(sale -> {
                    if (!sale.isDeleted()) {
                        reverseSaleStockMovements(sale, "DELETE");
                    }
                    Map<String, Object> oldState = new HashMap<>();
                    oldState.put("reference", sale.getReference());
                    oldState.put("totalAmount", sale.getTotalAmount());
                    
                    sale.setDeleted(true);
                    sale.setDeletedById(userId);
                    sale.setDeletedDate(LocalDate.now());
                    sale.setDeletedTime(LocalTime.now());
                    Sale savedSale = saleRepository.save(sale);
                    
                    auditLogService.logChange("SALE", savedSale.getId(), "DELETE", oldState, null);
                    return savedSale;
                })
                .orElseThrow(() -> new RuntimeException("Sale not found with id " + id));
    }

    private void calculateItemTotal(SaleItem item) {
        BigDecimal itemTotal = LineItemCalculator.calculateItemTotal(
                item.getPrice(), item.getQuantity(),
                item.getDiscountPercent(), item.getDiscountAmount(),
                item.getTaxPercent(), item.getTaxAmount()
        );
        item.setItemTotal(itemTotal);
    }

    private void recordSaleStockMovements(Sale sale, String suffix) {
        if (sale.getOutlet() == null) {
            throw new RuntimeException("Outlet is required for stock deduction.");
        }
        Long outletId = sale.getOutlet().getId();
        Long warehouseId = sale.getOutlet().getWarehouse() != null ? sale.getOutlet().getWarehouse().getId() : null;
        for (SaleItem item : sale.getSaleItem()) {
            StockMovementHelper.recordStockOut(
                    stockManagementService,
                    item.getProduct().getId(),
                    warehouseId,
                    outletId,
                    StockMovementHelper.toBigDecimal(item.getQuantity()),
                    StockTransactionType.SALE,
                    sale.getReference(),
                    "Sale",
                    suffix + "-" + item.getProduct().getId()
            );
        }
    }

    private void reverseSaleStockMovements(Sale sale, String suffix) {
        if (sale.getOutlet() == null) {
            return;
        }
        Long outletId = sale.getOutlet().getId();
        Long warehouseId = sale.getOutlet().getWarehouse() != null ? sale.getOutlet().getWarehouse().getId() : null;
        for (SaleItem item : sale.getSaleItem()) {
            StockMovementHelper.reverseStockOut(
                    stockManagementService,
                    item.getProduct().getId(),
                    warehouseId,
                    outletId,
                    StockMovementHelper.toBigDecimal(item.getQuantity()),
                    StockTransactionType.SALE,
                    sale.getReference(),
                    "Sale reversal",
                    suffix + "-" + item.getProduct().getId()
            );
        }
    }
}
