package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.PaymentTypeDto;
import com.digitalrangersbd.DeepManage.Entity.PaymentType;
import com.digitalrangersbd.DeepManage.Exception.BusinessValidationException;
import com.digitalrangersbd.DeepManage.Exception.DuplicateResourceException;
import com.digitalrangersbd.DeepManage.GlobalExceptionHandler.ErrorResponse;
import com.digitalrangersbd.DeepManage.Service.PaymentTypeService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDateTime;
import java.util.Collections;
import java.util.List;

@RestController
@RequestMapping("/payment")
public class PaymentTypeController {

    private final PaymentTypeService paymentTypeService;

    public PaymentTypeController(PaymentTypeService paymentTypeService) {
        this.paymentTypeService = paymentTypeService;
    }

    //Create new payment type
    @PostMapping("/add")
    public ResponseEntity<?> createPaymentType(@Valid @RequestBody PaymentTypeDto dto) {
        try {
            PaymentType created = paymentTypeService.createPaymentType(dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(created);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (DuplicateResourceException | BusinessValidationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponse(HttpStatus.CONFLICT.value(), HttpStatus.CONFLICT.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }

    //View all payment types
    @GetMapping("/view")
    public ResponseEntity<List<PaymentType>> getAllPaymentType() {
        try {
            return ResponseEntity.ok(paymentTypeService.getAllPaymentType());
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            return ResponseEntity.ok(Collections.emptyList());
        }
    }

    //View payment type by id
    @GetMapping("/view/{id}")
    public ResponseEntity<PaymentType> getPaymentTypeById(@PathVariable Long id) {
        try {
            return ResponseEntity.of(paymentTypeService.getPaymentTypeById(id));
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).build();
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).build();
        }
    }

    //Update payment type
    @PutMapping("/update/{id}")
    public ResponseEntity<?> updatePaymentType(@PathVariable Long id, @Valid @RequestBody PaymentTypeDto dto) {
        try {
            PaymentType updated = paymentTypeService.updatePaymentType(id, dto);
            return ResponseEntity.status(HttpStatus.CREATED).body(updated);
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (DuplicateResourceException | BusinessValidationException e) {
            return ResponseEntity.status(HttpStatus.CONFLICT).body(
                    new ErrorResponse(HttpStatus.CONFLICT.value(), HttpStatus.CONFLICT.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.INTERNAL_SERVER_ERROR).body(
                    new ErrorResponse(HttpStatus.INTERNAL_SERVER_ERROR.value(), HttpStatus.INTERNAL_SERVER_ERROR.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }

    //Delete payment type
    @DeleteMapping("/delete/{id}")
    public ResponseEntity<?> deletePaymentType(@PathVariable Long id) {
        try {
            paymentTypeService.deletePayment(id);
            return ResponseEntity.noContent().build();
        } catch (SecurityException e) {
            return ResponseEntity.status(HttpStatus.FORBIDDEN).body(
                    new ErrorResponse(HttpStatus.FORBIDDEN.value(), HttpStatus.FORBIDDEN.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (BusinessValidationException e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        } catch (Exception e) {
            return ResponseEntity.status(HttpStatus.BAD_REQUEST).body(
                    new ErrorResponse(HttpStatus.BAD_REQUEST.value(), HttpStatus.BAD_REQUEST.getReasonPhrase(), e.getMessage(), LocalDateTime.now().toString())
            );
        }
    }
}
