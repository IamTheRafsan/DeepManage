package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.LedgerInvoiceDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPartyDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentRequestDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentResultDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerStatementDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierPaymentDto;
import com.digitalrangersbd.DeepManage.Dto.SupplierPaymentRequestDto;
import com.digitalrangersbd.DeepManage.Service.SupplierLedgerService;
import com.digitalrangersbd.DeepManage.Service.SupplierPaymentService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Supplier dues and payments. Errors (no permission, not found, invalid
 * amount) are turned into 403 / 404 / 400 by {@code GlobalExceptionHandler}.
 */
@RestController
public class SupplierLedgerController {

    private final SupplierLedgerService supplierLedgerService;
    private final SupplierPaymentService supplierPaymentService;

    public SupplierLedgerController(SupplierLedgerService supplierLedgerService,
                                    SupplierPaymentService supplierPaymentService) {
        this.supplierLedgerService = supplierLedgerService;
        this.supplierPaymentService = supplierPaymentService;
    }

    // --- Ledger ---

    @GetMapping("/supplier-ledger/suppliers")
    public ResponseEntity<List<LedgerPartyDto>> getSuppliers() {
        return ResponseEntity.ok(supplierLedgerService.getSuppliers());
    }

    @GetMapping("/supplier-ledger/{supplierId}/statement")
    public ResponseEntity<LedgerStatementDto> getStatement(
            @PathVariable String supplierId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(supplierLedgerService.getStatement(supplierId, from, to));
    }

    @GetMapping("/supplier-ledger/{supplierId}/due-invoices")
    public ResponseEntity<List<LedgerInvoiceDto>> getDueInvoices(@PathVariable String supplierId) {
        return ResponseEntity.ok(supplierLedgerService.getDueInvoices(supplierId));
    }

    @PostMapping("/supplier-ledger/{supplierId}/pay")
    public ResponseEntity<LedgerPaymentResultDto> pay(@PathVariable String supplierId,
                                                      @RequestBody LedgerPaymentRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(supplierLedgerService.pay(supplierId, request));
    }

    // --- Single supplier payments ---

    @GetMapping("/supplier-payment/view")
    public ResponseEntity<List<SupplierPaymentDto>> getAllPayments() {
        return ResponseEntity.ok(supplierPaymentService.getAll());
    }

    @GetMapping("/supplier-payment/purchase/{purchaseId}")
    public ResponseEntity<List<SupplierPaymentDto>> getPaymentsByPurchase(@PathVariable Long purchaseId) {
        return ResponseEntity.ok(supplierPaymentService.getByPurchase(purchaseId));
    }

    @PostMapping("/supplier-payment/add")
    public ResponseEntity<SupplierPaymentDto> addPayment(@RequestBody SupplierPaymentRequestDto dto) {
        return ResponseEntity.status(HttpStatus.CREATED).body(supplierPaymentService.create(dto));
    }

    @DeleteMapping("/supplier-payment/delete/{id}")
    public ResponseEntity<SupplierPaymentDto> deletePayment(@PathVariable Long id) {
        return ResponseEntity.ok(supplierPaymentService.delete(id));
    }
}
