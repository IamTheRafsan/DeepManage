package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.StockMovementRequest;
import com.digitalrangersbd.DeepManage.Dto.WeightWastageDto;
import com.digitalrangersbd.DeepManage.Dto.WeightWastageUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.Enum.StockTransactionType;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.InsufficientStockException;
import com.digitalrangersbd.DeepManage.Exception.ResourceNotFoundException;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import com.digitalrangersbd.DeepManage.Util.StockMovementHelper;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional
public class WeightWastageService {

    private final WeightWastageRepository weightWastageRepository;
    private final WeightWastageItemRepository weightWastageItemRepository;
    private final RoleAuthorization roleAuthorization;
    private final PurchaseItemRepository purchaseItemRepository;
    private final PurchaseRepository purchaseRepository;
    private final ProductRepository productRepository;
    private final WarehouseRepository warehouseRepository;
    private final OutletRepository outletRepository;
    private final UserRepository userRepository;
    private final StockManagementService stockManagementService;

    public WeightWastageService(WeightWastageRepository weightWastageRepository,
                                WeightWastageItemRepository weightWastageItemRepository,
                                RoleAuthorization roleAuthorization,
                                PurchaseItemRepository purchaseItemRepository,
                                PurchaseRepository purchaseRepository,
                                ProductRepository productRepository,
                                WarehouseRepository warehouseRepository,
                                OutletRepository outletRepository,
                                UserRepository userRepository,
                                StockManagementService stockManagementService) {
        this.weightWastageRepository = weightWastageRepository;
        this.weightWastageItemRepository = weightWastageItemRepository;
        this.roleAuthorization = roleAuthorization;
        this.purchaseItemRepository = purchaseItemRepository;
        this.purchaseRepository = purchaseRepository;
        this.productRepository = productRepository;
        this.warehouseRepository = warehouseRepository;
        this.outletRepository = outletRepository;
        this.userRepository = userRepository;
        this.stockManagementService = stockManagementService;
    }

    //Create new Weight Wastage
    public WeightWastage createWeightWastage(WeightWastageDto dto){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasCreateWeightWastagePermission(userId)){
            throw new SecurityException("User does not have the permission to create weight wastage");
        }

        WeightWastage weightWastage = new WeightWastage();
        weightWastage.setReason(dto.getReason());
        weightWastage.setCreated_date(LocalDate.now());
        weightWastage.setCreated_time(LocalTime.now());
        weightWastage.setUpdated_date(LocalDate.now());
        weightWastage.setUpdated_time(LocalTime.now());

        if(dto.getWarehouseId() != null){
            Warehouse warehouse = warehouseRepository.findById(dto.getWarehouseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Warehouse not found"));
            weightWastage.setWarehouse(warehouse);
        }

        if(dto.getOutletId() != null){
            Outlet outlet = outletRepository.findById(dto.getOutletId())
                    .orElseThrow(() -> new ResourceNotFoundException("Outlet not found"));
            weightWastage.setOutlet(outlet);
        }

        if(dto.getPurchaseId() != null){
            Purchase purchase = purchaseRepository.findById(dto.getPurchaseId())
                    .orElseThrow(() -> new ResourceNotFoundException("Purchase ID not found"));
            weightWastage.setPurchase(purchase);
        }

        if(dto.getUserId() != null){
            User user = userRepository.findById(dto.getUserId())
                    .orElseThrow(() -> new RuntimeException("User not found"));
            weightWastage.setUser(user);
        }

        List<WeightWastageItem> weightWastageItems = dto.getWeightWastageItem();
        if(weightWastageItems != null && !weightWastageItems.isEmpty()){
            Set<Long> productIds = new HashSet<>();
            for(WeightWastageItem item : weightWastageItems){
                Long productId = null;
                if(item.getProduct() != null && item.getProduct().getId() != null) {
                    productId = item.getProduct().getId();
                } else if(item.getPurchaseItem() != null && item.getPurchaseItem().getId() != null) {
                    Long purchaseItemId = item.getPurchaseItem().getId();
                    PurchaseItem pi = purchaseItemRepository.findById(purchaseItemId)
                            .orElseThrow(() -> new ResourceNotFoundException("Purchase item not found: " + purchaseItemId));
                    productId = pi.getProduct().getId();
                    item.setPurchaseItem(pi);
                }

                if(productId == null) {
                    throw new BusinessValidationException("Each wastage item must specify a product.");
                }

                if(productIds.contains(productId)){
                    throw new BusinessValidationException("Duplicate product found in wastage items: " + productId);
                }
                productIds.add(productId);

                final Long finalProductId = productId;
                Product product = productRepository.findById(finalProductId)
                        .orElseThrow(() -> new ResourceNotFoundException("Product not found: " + finalProductId));
                item.setProduct(product);
                item.setWeightWastage(weightWastage);
                weightWastage.getWeightWastageItem().add(item);
            }
        }

        // Persist WeightWastage record first to obtain generated ID
        WeightWastage savedWeightWastage = weightWastageRepository.save(weightWastage);

        // Process stock movement for each item
        if(savedWeightWastage.getWeightWastageItem() != null) {
            for(WeightWastageItem item : savedWeightWastage.getWeightWastageItem()) {
                if(item.getQuantity() != null && item.getQuantity() > 0) {
                    stockManagementService.recordStockMovement(com.digitalrangersbd.DeepManage.Dto.StockMovementRequest.builder()
                            .productId(item.getProduct().getId())
                            .warehouseId(dto.getWarehouseId())
                            .outletId(dto.getOutletId())
                            .quantityIn(BigDecimal.ZERO)
                            .quantityOut(BigDecimal.valueOf(item.getQuantity()))
                            .transactionType(StockTransactionType.WEIGHT_WASTAGE)
                            .sourceReference("WW-" + savedWeightWastage.getId())
                            .reason(dto.getReason())
                            .allowNegative(true)
                            .idempotencyKey("WEIGHT_WASTAGE-OUT-WW-" + savedWeightWastage.getId() + "-" + item.getProduct().getId() + "-" + item.getId())
                            .build());
                }
            }
        }

        return savedWeightWastage;
    }

    //View all weight wastage
    public List<WeightWastage> getAllWeightWastage(){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewWeightWastagePermission(userId)){
            throw new SecurityException("User does not have the permission to view weight wastage.");
        }
        return weightWastageRepository.findByDeletedFalseOrderByIdDesc();
    }

    //View weight wastage by id
    public Optional<WeightWastage> getWeightWastageById(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewWeightWastagePermission(userId)){
            throw new SecurityException("User does not have the permission to view weight wastage.");
        }
        return weightWastageRepository.findById(id);
    }

    //Update weight wastage - Blocked for audit integrity
    public WeightWastage updateWeightWastage(Long id, WeightWastageUpdateDto dto){
        throw new BusinessValidationException("Weight wastage records cannot be updated once created to maintain inventory and audit integrity. If an adjustment is needed, please submit a Stock Adjustment.");
    }

    //Delete Weight wastage - Blocked for audit integrity
    public WeightWastage deleteWeightWastage(Long id){
        throw new BusinessValidationException("Weight wastage records cannot be deleted once created to maintain inventory and audit integrity. If an adjustment is needed, please submit a Stock Adjustment.");
    }
}
