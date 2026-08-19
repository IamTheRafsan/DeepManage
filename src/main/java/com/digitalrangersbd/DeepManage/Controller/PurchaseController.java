package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.PurchaseDto;
import com.digitalrangersbd.DeepManage.Dto.PurchaseUpdateDto;
import com.digitalrangersbd.DeepManage.Entity.Purchase;
import com.digitalrangersbd.DeepManage.Service.PurchaseService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Collections;
import java.util.List;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;

@RestController
@RequestMapping("/purchase")
public class PurchaseController {

    private final PurchaseService purchaseService;

    public PurchaseController(PurchaseService purchaseService) {
        this.purchaseService = purchaseService;
    }

    //create new purchase
    @PostMapping("/add")
    public ResponseEntity<?> createPurchase(@Valid @RequestBody PurchaseDto dto){
        try{
            Purchase purchase = purchaseService.createPurchase(dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(purchase);
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(Collections.singletonMap("message", e.getMessage()));
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(Collections.singletonMap("message", e.getMessage()));
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(Collections.singletonMap("message", "An unexpected error occurred: " + e.getMessage()));
        }
    }

    //get all purchase (Paginated)
    @GetMapping("/view")
    public ResponseEntity<Page<Purchase>> getAllPurchase(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size){
        try{
            Pageable pageable = PageRequest.of(page, size);
            return ResponseEntity.ok(purchaseService.getAllPurchase(pageable));
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch(Exception e) {
            return ResponseEntity.ok(Page.empty());
        }

    }

    //Get Purchase by id
    @GetMapping("/view/{id}")
    public ResponseEntity<Purchase> getPurchaseById(@PathVariable Long id){
        try{
            return ResponseEntity.of(purchaseService.getPurchaseById(id));
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Update Purchase
    @PutMapping("/update/{id}")
    public ResponseEntity<Purchase> updatePurchase(@PathVariable Long id, @Valid @RequestBody PurchaseUpdateDto dto){
        try{
            Purchase updatedPurchase = purchaseService.updatePurchase(id,dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(updatedPurchase);
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Delete Purchase
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<Boolean> deletePurchase(@PathVariable Long id){
        try{
            Purchase deletedPurchase = purchaseService.deletePurchase(id);

            if(deletedPurchase != null){
                return ResponseEntity.noContent().build();
            }else{
                return ResponseEntity.notFound().build();
            }
        }
        catch(SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        }
        catch(RuntimeException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).build();
        }
        catch(Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
