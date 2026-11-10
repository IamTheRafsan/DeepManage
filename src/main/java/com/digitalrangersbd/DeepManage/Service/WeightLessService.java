package com.digitalrangersbd.DeepManage.Service;

import com.digitalrangersbd.DeepManage.Authorization.RoleAuthorization;
import com.digitalrangersbd.DeepManage.Dto.WeightLessDto;
import com.digitalrangersbd.DeepManage.Dto.WeightLessItemDto;
import com.digitalrangersbd.DeepManage.Dto.WeightLessUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.*;
import com.digitalrangersbd.DeepManage.JWT.UserContext;
import com.digitalrangersbd.DeepManage.Repository.*;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

@Service
@Transactional
public class WeightLessService {

    private final WeightLessRepository weightLessRepository;
    private final RoleAuthorization roleAuthorization;
    private final PurchaseRepository purchaseRepository;
    private final ProductRepository productRepository;
    private final WeightLessItemRepository weightLessItemRepository;
    private final PurchaseItemRepository purchaseItemRepository;
    private final UserRepository userRepository;

    private final StockManagementService stockManagementService;

    public WeightLessService(WeightLessRepository weightLessRepository, RoleAuthorization roleAuthorization, PurchaseRepository purchaseRepository, ProductRepository productRepository, WeightLessItemRepository weightLessItemRepository, PurchaseItemRepository purchaseItemRepository, UserRepository userRepository, StockManagementService stockManagementService) {
        this.weightLessRepository = weightLessRepository;
        this.roleAuthorization = roleAuthorization;
        this.purchaseRepository = purchaseRepository;
        this.productRepository = productRepository;
        this.weightLessItemRepository = weightLessItemRepository;
        this.purchaseItemRepository = purchaseItemRepository;
        this.userRepository = userRepository;
        this.stockManagementService = stockManagementService;
    }

    //Create Weight Less
    public WeightLess createWeightLess(WeightLessDto dto) {

        String userId = UserContext.getUserId();
        if (!roleAuthorization.hasCreateWeightLessPermission(userId)) {
            throw new SecurityException("User does not have the permission to create weightless record");
        }
//        if(purchaseRepository.existsById(dto.getPurchaseId())){
//            throw new RuntimeException("Weightless entry already exists");
//        }
        else {
            WeightLess weightLess = new WeightLess();

            weightLess.setReason(dto.getReason());
            weightLess.setCreated_date(LocalDate.now());
            weightLess.setCreated_time(LocalTime.now());
            weightLess.setUpdated_date(LocalDate.now());
            weightLess.setUpdated_time(LocalTime.now());

            if(dto.getPurchaseId() != null){
                Purchase purchase = purchaseRepository.findById(dto.getPurchaseId())
                        .orElseThrow(() -> new com.digitalrangersbd.DeepManage.Exception.ResourceNotFoundException("Purchase ID not found"));
                weightLess.setPurchase(purchase);
            }

            if(dto.getUserId() != null){
                User user = userRepository.findById(dto.getUserId())
                        .orElseThrow(() -> new RuntimeException("User not found"));
                weightLess.setUser(user);
            }

            List<WeightLessItem> weightLessItems = dto.getWeightLessItem();
            if (weightLessItems != null && !weightLessItems.isEmpty()) {
                // Check for duplicate purchase item ID
                Set<Long> purchaseItemIds = new HashSet<>();
                for(WeightLessItem item : weightLessItems){
                    Long purchaseItemId = item.getPurchaseItem().getId();
                    if(purchaseItemIds.contains(purchaseItemId)){
                        throw new RuntimeException("Duplicate purchase item ID found: " + purchaseItemId + ". Each purchase item can only be added once.");
                    }
                    purchaseItemIds.add(purchaseItemId);

                    PurchaseItem purchaseItem = purchaseItemRepository.findById(purchaseItemId)
                            .orElseThrow(() -> new RuntimeException("Purchase item not found: " + purchaseItemId));

                    if(!purchaseItem.getPurchase().getId().equals(dto.getPurchaseId())) {
                        throw new RuntimeException("Purchase item ID " + purchaseItemId +
                                " does not belong to purchase ID " + dto.getPurchaseId());
                    }

                    item.setPurchaseItem(purchaseItem);
                    item.setWeightLess(weightLess);
                    weightLess.getWeightLessItem().add(item);
                }
            }

            WeightLess saved = weightLessRepository.save(weightLess);
            recordWeightLessStockMovements(saved, "CREATE");
            return saved;
        }
    }

    private void recordWeightLessStockMovements(WeightLess wl, String suffix) {
        if (wl.getPurchase() != null && wl.getPurchase().getWarehouse() != null) {
            Long warehouseId = wl.getPurchase().getWarehouse().getId();
            for (WeightLessItem item : wl.getWeightLessItem()) {
                if (item.getQuantity() != null && item.getQuantity() > 0) {
                    // Use builder directly so we can set allowNegative=true.
                    // Weight loss represents stock that was never actually received from the
                    // supplier, so it is legitimate for it to bring recorded stock below zero
                    // in edge cases (e.g. weight loss discovered after partial sales).
                    stockManagementService.recordStockMovement(
                        com.digitalrangersbd.DeepManage.Dto.StockMovementRequest.builder()
                            .productId(item.getPurchaseItem().getProduct().getId())
                            .warehouseId(warehouseId)
                            .outletId(null)
                            .quantityIn(java.math.BigDecimal.ZERO)
                            .quantityOut(com.digitalrangersbd.DeepManage.Util.StockMovementHelper.toBigDecimal(item.getQuantity()))
                            .transactionType(com.digitalrangersbd.DeepManage.Enum.StockTransactionType.WEIGHT_LESS)
                            .sourceReference(wl.getPurchase().getReference())
                            .reason(wl.getReason() != null ? wl.getReason() : "Supplier Delivery Weight Loss / Shortage")
                            .allowNegative(true)
                            .idempotencyKey("WEIGHT_LESS-OUT-" + wl.getPurchase().getReference()
                                + "-" + item.getPurchaseItem().getProduct().getId()
                                + "-" + suffix + "-" + wl.getId() + "-" + item.getPurchaseItem().getId())
                            .build()
                    );
                }
            }
        }
    }

    //View all weight less
    public List<WeightLess> getAllWeightLess(){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewWeightLessPermission(userId)){
            throw new SecurityException("User does not have the permission to view weightless.");
        }
        else{
            return weightLessRepository.findByDeletedFalseOrderByIdDesc();
        }
    }

    //View weight less by id
    public Optional<WeightLess> getWeightLessById(Long id){

        String userId = UserContext.getUserId();
        if(!roleAuthorization.hasViewWeightLessPermission(userId)){
            throw new SecurityException("User does not have the permission to view weightless.");
        }
        else{
            return weightLessRepository.findById(id);
        }
    }

    //Update weight less
    public WeightLess updateWeightLess(Long id, WeightLessUpdateDto dto){
        throw new com.digitalrangersbd.DeepManage.Exception.BusinessValidationException(
            "Weightless records cannot be updated once created to maintain inventory and audit integrity. " +
            "If an adjustment is needed, please submit a Stock Adjustment."
        );
    }

    //Delete Weight less
    public WeightLess deleteWeightLess(Long id){
        throw new com.digitalrangersbd.DeepManage.Exception.BusinessValidationException(
            "Weightless records cannot be deleted once created to maintain inventory and audit integrity. " +
            "If an adjustment is needed, please submit a Stock Adjustment."
        );
    }
}