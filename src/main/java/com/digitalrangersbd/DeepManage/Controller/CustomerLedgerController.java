package com.digitalrangersbd.DeepManage.Controller;

import com.digitalrangersbd.DeepManage.Dto.LedgerInvoiceDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPartyDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentRequestDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerPaymentResultDto;
import com.digitalrangersbd.DeepManage.Dto.LedgerStatementDto;
import com.digitalrangersbd.DeepManage.Service.CustomerLedgerService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/**
 * Customer dues. Errors (no permission, not found, invalid amount) are turned
 * into 403 / 404 / 400 responses by {@code GlobalExceptionHandler}.
 */
@RestController
@RequestMapping("/customer-ledger")
public class CustomerLedgerController {

    private final CustomerLedgerService customerLedgerService;

    public CustomerLedgerController(CustomerLedgerService customerLedgerService) {
        this.customerLedgerService = customerLedgerService;
    }

    @GetMapping("/customers")
    public ResponseEntity<List<LedgerPartyDto>> getCustomers() {
        return ResponseEntity.ok(customerLedgerService.getCustomers());
    }

    @GetMapping("/{customerId}/statement")
    public ResponseEntity<LedgerStatementDto> getStatement(
            @PathVariable String customerId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate to) {
        return ResponseEntity.ok(customerLedgerService.getStatement(customerId, from, to));
    }

    @GetMapping("/{customerId}/due-invoices")
    public ResponseEntity<List<LedgerInvoiceDto>> getDueInvoices(@PathVariable String customerId) {
        return ResponseEntity.ok(customerLedgerService.getDueInvoices(customerId));
    }

    @PostMapping("/{customerId}/collect")
    public ResponseEntity<LedgerPaymentResultDto> collect(@PathVariable String customerId,
                                                          @RequestBody LedgerPaymentRequestDto request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(customerLedgerService.collect(customerId, request));
    }
}
