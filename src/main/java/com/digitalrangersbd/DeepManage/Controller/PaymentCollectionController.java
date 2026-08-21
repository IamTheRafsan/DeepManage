package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.PaymentCollectionDto;
import com.digitalrangersbd.DeepManage.Dto.PaymentCollectionRequestDto;
import com.digitalrangersbd.DeepManage.Service.PaymentCollectionService;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/payment-collection")
public class PaymentCollectionController {

    private final PaymentCollectionService paymentCollectionService;

    public PaymentCollectionController(PaymentCollectionService paymentCollectionService) {
        this.paymentCollectionService = paymentCollectionService;
    }

    @GetMapping("/view")
    public ResponseEntity<List<PaymentCollectionDto>> getAllPaymentCollections() {
        try {
            return ResponseEntity.ok(paymentCollectionService.getAllPaymentCollections());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @GetMapping("/sale/{saleId}")
    public ResponseEntity<List<PaymentCollectionDto>> getCollectionsBySaleId(@PathVariable Long saleId) {
        try {
            return ResponseEntity.ok(paymentCollectionService.getCollectionsBySaleId(saleId));
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @PostMapping("/add")
    public ResponseEntity<?> createPaymentCollection(@RequestBody PaymentCollectionRequestDto dto) {
        try {
            PaymentCollectionDto created = paymentCollectionService.createPaymentCollection(dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (IllegalArgumentException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(e.getMessage());
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    @DeleteMapping("/delete/{id}")
    public ResponseEntity<?> deletePaymentCollection(@PathVariable Long id) {
        try {
            PaymentCollectionDto deleted = paymentCollectionService.deletePaymentCollection(id);
            return ResponseEntity.ok(deleted);
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }
}
