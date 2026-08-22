package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.TrashItemDto;
import com.digitalrangersbd.DeepManage.Entity.BaseEntity;
import com.digitalrangersbd.DeepManage.Enum.Permission;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.digitalrangersbd.DeepManage.Enum.MembershipStatus;
import com.digitalrangersbd.DeepManage.JWT.TenantContext;
import java.time.Instant;

@Service
@RequiredArgsConstructor
@Transactional
public class TrashService {

    private final ProductRepository productRepository;
    private final UserRepository userRepository;
    private final MembershipRepository membershipRepository;
    private final WarehouseRepository warehouseRepository;
    private final OutletRepository outletRepository;
    private final CategoryRepository categoryRepository;
    private final BrandRepository brandRepository;
    private final PaymentTypeRepository paymentTypeRepository;
    private final SaleRepository saleRepository;
    private final PurchaseRepository purchaseRepository;
    private final ExpenseRepository expenseRepository;
    private final RoleAuthorization roleAuthorization;

    private final SaleReturnRepository saleReturnRepository;
    private final PurchaseReturnRepository purchaseReturnRepository;

    private void checkViewPermission(String entityType) {
        String userId = UserContext.getUserId();
        Permission permission = switch (entityType) {
            case "product" -> Permission.VIEW_PRODUCT;
            case "user" -> Permission.VIEW_USER;
            case "warehouse" -> Permission.VIEW_WAREHOUSE;
            case "outlet" -> Permission.VIEW_OUTLET;
            case "category" -> Permission.VIEW_CATEGORY;
            case "brand" -> Permission.VIEW_BRAND;
            case "payment-type" -> Permission.VIEW_PAYMENT_TYPE;
            case "sale", "sale-return" -> Permission.VIEW_SALE;
            case "purchase", "purchase-return" -> Permission.VIEW_PURCHASE;
            case "expense" -> Permission.VIEW_EXPENSE;
            default -> throw new IllegalArgumentException("Unknown trash entity type: " + entityType);
        };
        if (!roleAuthorization.hasPermission(userId, permission)) {
            throw new SecurityException("User does not have permission to view deleted " + entityType);
        }
    }

    private void checkRestorePermission(String entityType) {
        String userId = UserContext.getUserId();
        Permission permission = switch (entityType) {
            case "product" -> Permission.UPDATE_PRODUCT;
            case "user" -> Permission.UPDATE_USER;
            case "warehouse" -> Permission.UPDATE_WAREHOUSE;
            case "outlet" -> Permission.UPDATE_OUTLET;
            case "category" -> Permission.UPDATE_CATEGORY;
            case "brand" -> Permission.UPDATE_BRAND;
            case "payment-type" -> Permission.UPDATE_PAYMENT_TYPE;
            case "sale", "sale-return" -> Permission.UPDATE_SALE;
            case "purchase", "purchase-return" -> Permission.UPDATE_PURCHASE;
            case "expense" -> Permission.UPDATE_EXPENSE;
            default -> throw new IllegalArgumentException("Unknown trash entity type: " + entityType);
        };
        if (!roleAuthorization.hasPermission(userId, permission)) {
            throw new SecurityException("User does not have permission to restore " + entityType);
        }
    }

    public Page<TrashItemDto> getDeleted(String entityType, Pageable pageable) {
        checkViewPermission(entityType);
        return switch (entityType) {
            case "product" -> productRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getName(), e));
            case "user" -> userRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getUser_id(), (e.getFirstName() + " " + (e.getLastName() == null ? "" : e.getLastName())).trim(), e));
            case "warehouse" -> warehouseRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getName(), e));
            case "outlet" -> outletRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getName(), e));
            case "category" -> categoryRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getName(), e));
            case "brand" -> brandRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getName(), e));
            case "payment-type" -> paymentTypeRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getName(), e));
            case "sale" -> saleRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getReference(), e));
            case "sale-return" -> saleReturnRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getReference(), e));
            case "purchase" -> purchaseRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getReference(), e));
            case "purchase-return" -> purchaseReturnRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getReference(), e));
            case "expense" -> expenseRepository.findByDeletedTrue(pageable)
                    .map(e -> toDto(e.getId().toString(), e.getName(), e));
            default -> throw new IllegalArgumentException("Unknown trash entity type: " + entityType);
        };
    }

    public void restore(String entityType, String id) {
        checkRestorePermission(entityType);
        BaseEntity entity = switch (entityType) {
            case "product" -> productRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Product not found: " + id));
            case "user" -> userRepository.findById(id)
                    .orElseThrow(() -> new RuntimeException("User not found: " + id));
            case "warehouse" -> warehouseRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Warehouse not found: " + id));
            case "outlet" -> outletRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Outlet not found: " + id));
            case "category" -> categoryRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Category not found: " + id));
            case "brand" -> brandRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Brand not found: " + id));
            case "payment-type" -> paymentTypeRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Payment type not found: " + id));
            case "sale" -> saleRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Sale not found: " + id));
            case "sale-return" -> saleReturnRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Sale Return not found: " + id));
            case "purchase" -> purchaseRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Purchase not found: " + id));
            case "purchase-return" -> purchaseReturnRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Purchase Return not found: " + id));
            case "expense" -> expenseRepository.findById(Long.parseLong(id))
                    .orElseThrow(() -> new RuntimeException("Expense not found: " + id));
            default -> throw new IllegalArgumentException("Unknown trash entity type: " + entityType);
        };

        if (!entity.isDeleted()) {
            throw new RuntimeException("Record is not deleted: " + entityType + "/" + id);
        }

        entity.setDeleted(false);
        entity.setDeletedById(null);
        entity.setDeletedByName(null);
        entity.setDeletedDate(null);
        entity.setDeletedTime(null);

        switch (entityType) {
            case "product" -> productRepository.save((com.digitalrangersbd.DeepManage.Entity.Product) entity);
            case "user" -> {
                com.digitalrangersbd.DeepManage.Entity.User u = (com.digitalrangersbd.DeepManage.Entity.User) entity;
                userRepository.save(u);
                membershipRepository.findByUserId(u.getUser_id())
                        .ifPresent(m -> {
                            m.setStatus(MembershipStatus.ACTIVE);
                            m.setUpdatedAt(Instant.now());
                            membershipRepository.save(m);
                        });
            }
            case "warehouse" -> warehouseRepository.save((com.digitalrangersbd.DeepManage.Entity.Warehouse) entity);
            case "outlet" -> outletRepository.save((com.digitalrangersbd.DeepManage.Entity.Outlet) entity);
            case "category" -> categoryRepository.save((com.digitalrangersbd.DeepManage.Entity.Category) entity);
            case "brand" -> brandRepository.save((com.digitalrangersbd.DeepManage.Entity.Brand) entity);
            case "payment-type" -> paymentTypeRepository.save((com.digitalrangersbd.DeepManage.Entity.PaymentType) entity);
            case "sale" -> {
                com.digitalrangersbd.DeepManage.Entity.Sale s = (com.digitalrangersbd.DeepManage.Entity.Sale) entity;
                saleRepository.save(s);
                recordSaleStockMovements(s, "RESTORE");
            }
            case "sale-return" -> {
                com.digitalrangersbd.DeepManage.Entity.SaleReturn sr = (com.digitalrangersbd.DeepManage.Entity.SaleReturn) entity;
                saleReturnRepository.save(sr);
                recordSaleReturnStockMovements(sr, "RESTORE");
            }
            case "purchase" -> purchaseRepository.save((com.digitalrangersbd.DeepManage.Entity.Purchase) entity);
            case "purchase-return" -> purchaseReturnRepository.save((com.digitalrangersbd.DeepManage.Entity.PurchaseReturn) entity);
            case "expense" -> expenseRepository.save((com.digitalrangersbd.DeepManage.Entity.Expense) entity);
        }
    }

    private final StockManagementService stockManagementService;

    private void recordSaleStockMovements(com.digitalrangersbd.DeepManage.Entity.Sale sale, String suffix) {
        if (sale.getOutlet() == null) return;
        Long outletId = sale.getOutlet().getId();
        Long warehouseId = sale.getOutlet().getWarehouse() != null ? sale.getOutlet().getWarehouse().getId() : null;
        for (com.digitalrangersbd.DeepManage.Entity.SaleItem item : sale.getSaleItem()) {
            com.digitalrangersbd.DeepManage.Util.StockMovementHelper.recordStockOut(
                    stockManagementService,
                    item.getProduct().getId(),
                    warehouseId,
                    outletId,
                    com.digitalrangersbd.DeepManage.Util.StockMovementHelper.toBigDecimal(item.getQuantity()),
                    com.digitalrangersbd.DeepManage.Enum.StockTransactionType.SALE,
                    sale.getReference(),
                    "Sale Restored",
                    suffix + "-" + sale.getId() + "-" + item.getProduct().getId()
            );
        }
    }

    private void recordSaleReturnStockMovements(com.digitalrangersbd.DeepManage.Entity.SaleReturn saleReturn, String suffix) {
        if (saleReturn.getSale() == null || saleReturn.getSale().getOutlet() == null) return;
        Long outletId = saleReturn.getSale().getOutlet().getId();
        Long warehouseId = saleReturn.getSale().getOutlet().getWarehouse() != null ? saleReturn.getSale().getOutlet().getWarehouse().getId() : null;
        for (com.digitalrangersbd.DeepManage.Entity.SaleReturnItem item : saleReturn.getSaleReturnItems()) {
            com.digitalrangersbd.DeepManage.Util.StockMovementHelper.recordStockIn(
                    stockManagementService,
                    item.getSaleItem().getProduct().getId(),
                    warehouseId,
                    outletId,
                    com.digitalrangersbd.DeepManage.Util.StockMovementHelper.toBigDecimal(item.getQuantity()),
                    com.digitalrangersbd.DeepManage.Enum.StockTransactionType.SALE_RETURN,
                    saleReturn.getReference(),
                    "Sale Return Restored",
                    suffix + "-" + saleReturn.getId() + "-" + item.getSaleItem().getProduct().getId()
            );
        }
    }

    private TrashItemDto toDto(String id, String displayName, BaseEntity e) {
        return new TrashItemDto(id, displayName, e.getDeletedById(), e.getDeletedByName(),
                e.getDeletedDate(), e.getDeletedTime());
    }
}
