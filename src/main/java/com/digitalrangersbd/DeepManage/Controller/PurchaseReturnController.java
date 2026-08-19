package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.PurchaseReturnDto;
import com.digitalrangersbd.DeepManage.Dto.PurchaseReturnResponseDto;
import com.digitalrangersbd.DeepManage.Dto.PurchaseReturnUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.PurchaseReturn;
import com.digitalrangersbd.DeepManage.Service.PurchaseReturnService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/purchase-return")
public class PurchaseReturnController {

    private final PurchaseReturnService purchaseReturnService;

    @Autowired
    public PurchaseReturnController(PurchaseReturnService purchaseReturnService) {
        this.purchaseReturnService = purchaseReturnService;
    }

    @PostMapping("/add")
    public ResponseEntity<?> createPurchaseReturn(@RequestBody PurchaseReturnDto dto) {
        try {
            return ResponseEntity.ok(purchaseReturnService.createPurchaseReturn(dto));
        } catch (com.digitalrangersbd.DeepManage.Exception.BusinessValidationException | IllegalArgumentException e) {
            return ResponseEntity.badRequest().body(java.util.Collections.singletonMap("message", e.getMessage()));
        } catch (Exception e) {
            return ResponseEntity.status(500).body(java.util.Collections.singletonMap("message", e.getMessage()));
        }
    }

    @GetMapping("/view")
    public ResponseEntity<List<PurchaseReturnResponseDto>> getAllPurchaseReturns() {
        return ResponseEntity.ok(purchaseReturnService.getAllPurchaseReturns());
    }

    @GetMapping("/view/{id}")
    public ResponseEntity<PurchaseReturnResponseDto> getPurchaseReturnById(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseReturnService.getPurchaseReturnById(id));
    }

    @PutMapping("/update/{id}")
    public ResponseEntity<PurchaseReturnResponseDto> updatePurchaseReturn(@PathVariable Long id, @RequestBody PurchaseReturnUpdateDto dto) {
        return ResponseEntity.ok(purchaseReturnService.updatePurchaseReturn(id, dto));
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<PurchaseReturn> deletePurchaseReturn(@PathVariable Long id) {
        return ResponseEntity.ok(purchaseReturnService.deletePurchaseReturn(id));
    }
}
