package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Entity.PaymentCollection;
import com.digitalrangersbd.DeepManage.Service.PaymentCollectionService;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/payment-collections")
@CrossOrigin("*")
public class PaymentCollectionController {

    @Autowired
    private PaymentCollectionService paymentCollectionService;

    @GetMapping
    public ResponseEntity<List<PaymentCollection>> getAllPaymentCollections() {
        return ResponseEntity.ok(paymentCollectionService.getAllPaymentCollections());
    }

    @PostMapping
    public ResponseEntity<PaymentCollection> createPaymentCollection(@RequestBody PaymentCollection paymentCollection) {
        return ResponseEntity.ok(paymentCollectionService.createPaymentCollection(paymentCollection));
    }
}
